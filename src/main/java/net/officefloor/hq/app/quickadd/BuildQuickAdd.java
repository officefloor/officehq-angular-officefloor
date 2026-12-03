package net.officefloor.hq.app.quickadd;

import java.time.LocalDate;
import java.util.Optional;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.claim.LateEntries;
import net.officefloor.hq.app.claim.ClosedPeriods;
import net.officefloor.hq.app.claim.InvalidClaimException;
import net.officefloor.hq.app.claim.Retirement;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * One change: every rule of the claim is checked before the person is created, so a refused
 * quick-add stores nothing and audits nothing. A new person takes the sheet's default grade; the claim is a draft
 * dated the sheet's entry date while set, else its today with an empty note.
 */
public class BuildQuickAdd {

    public void build(@PathVariable("sheetId") String sheetId, @Val ValidQuickAdd request, SheetRepository sheets,
            PersonRepository people, net.officefloor.hq.app.grade.GradeRepository grades, ClaimRepository claims, PeriodRepository periods, net.officefloor.hq.app.settings.SettingsRepository settings, Audit audit, Rollup rollup,
            Out<QuickAddResponse> out) throws SheetNotFoundException, InvalidClaimException {
        String id = sheetId.trim();
        LocalDate today = settings.newClaimDate(id, sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id)));
        String newGrade = settings.defaultGrade(id);
        Optional<PersonResponse> found = people.findByName(id, request.name());
        ClosedPeriods.refuse(periods, id, found.isPresent() ? claims.dueByFor(id, found.get().id(), today)
                : claims.dueByForNew(id, newGrade, today));
        PersonResponse person;
        if (found.isPresent()) {
            person = found.get();
            Retirement.refuse(people, id, person.id(), today);
        } else {
            if (people.usedInTree(id, request.name())) {
                throw new InvalidClaimException("The name " + request.name().trim()
                        + " is already a name or alias in this sheet's tree.");
            }
            if (grades.isRetired(id, newGrade)) {
                throw new InvalidClaimException("The grade " + newGrade + " is retired and cannot be chosen.");
            }
            Rollup.Snapshot before = rollup.take(id);
            person = people.add(id, request.name(), newGrade);
            audit.change("PERSON_ADDED", id, request.user(), "name=" + person.name(), "grade=" + person.grade());
            rollup.record(id, request.user(), before);
        }
        Rollup.Snapshot before = rollup.take(id);
        ClaimResponse claim = claims.add(id, person.id(), request.amount(), today, "");
        audit.change("CLAIM_ADDED", id, request.user(), "person=" + person.name(), "amount=" + claim.amount(),
                "date=" + claim.date());
        LateEntries.record(periods, claims, audit, id, request.user(), person.name(), claim);
        claims.log(id, claim.id(), request.user());
        claim = claims.find(id, claim.id()).orElse(claim);
        rollup.record(id, request.user(), before);
        out.set(new QuickAddResponse(person, found.isEmpty(), claim));
    }
}
