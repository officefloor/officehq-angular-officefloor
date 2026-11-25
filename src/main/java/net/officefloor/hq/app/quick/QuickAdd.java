package net.officefloor.hq.app.quick;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimInput;
import net.officefloor.hq.app.claim.ClaimRequest;
import net.officefloor.hq.app.claim.ClaimStore;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.InvalidPersonException;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonInput;
import net.officefloor.hq.app.person.PersonRequest;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/quick-add: add a DRAFT claim of the amount, dated the entry date while set, else the sheet's today,
 * with an empty note, to the named person, first adding them with the sheet's default grade (A unless set, or when it is retired) when the name is not on
 * the sheet. One change: every rule of the person and claim forms is checked before anything is
 * written, and a refusal (rolled back with the transaction) leaves no person behind.
 */
public class QuickAdd {
    public void create(@PathVariable("sheetId") String sheetId, @RequestBody QuickAddRequest request,
            SheetStore sheets, PersonStore people, ClaimStore claims, PeriodStore periods, Audit audit,
            Rollup rollup, SettingsStore roles, net.officefloor.hq.app.settings.GradeStore grades,
            ObjectResponse<QuickAdded> response) throws InvalidPersonException, InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidPersonException("Load the sheet first.");
        String name = request == null ? null : request.name();
        String amount = request == null ? null : request.amount();
        String user = request == null ? null : request.user();
        if (roles.viewer(sheet, (user == null ? "" : user.trim()))) throw new InvalidPersonException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidPersonException(Role.ARCHIVED_REFUSED);
        String defaultGrade = grades.usable(sheet, roles.defaultGrade(sheet));
        PersonInput person = PersonInput.of(new PersonRequest(name, defaultGrade, user, null, null, null, null, null));
        ClaimInput claim = ClaimInput.of(new ClaimRequest(amount, "", "", user, null, null, null), roles.claimDefaultDate(sheet, today));
        Person p = people.findByName(sheet, person.name());
        // the claim's period is the one containing the due-by it would be fixed with
        LocalDate dueBy = p != null ? claims.dueByFor(sheet, p.id(), claim.date())
                : claims.businessDaysAfter(sheet, claim.date(), claims.termsForGrade(sheet, defaultGrade, today));
        String closed = periods.closedOn(sheet, dueBy);
        if (closed != null)
            throw new InvalidClaimException("Period " + closed + " is closed; its claims cannot change.");

        boolean added = p == null;
        if (added) {
            Rollup.Snapshot before = rollup.snapshot(sheet);
            p = people.add(sheet, person);
            audit.change("PERSON_ADDED", sheet, person.user(), "name=" + p.name(), "grade=" + p.grade());
            rollup.audit(sheet, person.user(), before);
        }
        if (p.retiredFrom() != null && claim.date().isAfter(java.time.LocalDate.parse(p.retiredFrom())))
            throw new InvalidClaimException("This person is retired from " + p.retiredFrom()
                    + "; a claim cannot be dated after that.");
        var past = people.pastRetirementOn(sheet, p.id(), claim.date());
        if (past != null)
            throw new InvalidClaimException("This person was retired from " + past.from() + " to " + past.to()
                    + "; a claim cannot be dated within that.");
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim created = claims.add(sheet, p.id(), claim);
        claims.log(sheet, created.id(), created.status(), claim.user(), today, rollup.dueText(sheet, created));
        Claim saved = claims.find(sheet, created.id());
        audit.change("CLAIM_ADDED", sheet, claim.user(), "person=" + p.name(),
                "amount=" + saved.amount(), "date=" + saved.date());
        saved = net.officefloor.hq.app.claim.LateEntry.record(periods, claims, audit, sheet, claim.user(), p.name(), saved);
        rollup.audit(sheet, claim.user(), before);
        response.send(new QuickAdded(p, added, saved));
    }
}
