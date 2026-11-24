package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.settings.Role;
import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.person.PersonStore;
import net.officefloor.hq.app.sheet.SheetStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** POST /api/sheets/{sheetId}/people/{personId}/claims: add a claim to a person and return it. */
public class AddClaim {
    public void create(@PathVariable("sheetId") String sheetId, @PathVariable("personId") String personId,
            @RequestBody ClaimRequest request, SheetStore sheets, ClaimStore store, Audit audit, Rollup rollup, PeriodStore periods,
            PersonStore people, SettingsStore roles, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        response.send(add(sheet, personId, request, sheets, store, audit, rollup, periods, people, roles));
    }

    /** Add a claim to a person by every rule of the claim form; the claim as stored. */
    static Claim add(String sheet, String personId, ClaimRequest request, SheetStore sheets, ClaimStore store,
            Audit audit, Rollup rollup, PeriodStore periods, PersonStore people, SettingsStore roles)
            throws InvalidClaimException {
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        ClaimInput in = ClaimInput.of(request, roles.claimDefaultDate(sheet, today));
        if (roles.viewer(sheet, in.user())) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long person;
        try {
            person = Long.parseLong(personId == null ? "" : personId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such person on this sheet.");
        }
        if (!store.personOnSheet(sheet, person)) throw new InvalidClaimException("No such person on this sheet.");
        ClaimGuard.notClosed(periods, sheet, store.dueByFor(sheet, person, in.date()));
        ClaimGuard.notAfterRetirement(people, sheet, person, in.date());
        ClaimGuard.corrects(store, sheet, person, in);
        ClaimGuard.refFree(store, sheet, in, null);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim added = store.add(sheet, person, in);
        store.log(sheet, added.id(), added.status(), in.user(), today, rollup.dueText(sheet, added));
        Claim saved = store.find(sheet, added.id());
        String name = store.personName(sheet, person);
        audit.change("CLAIM_ADDED", sheet, in.user(), saved.addedFields(name));
        saved = LateEntry.record(periods, store, audit, sheet, in.user(), name, saved);
        rollup.audit(sheet, in.user(), before);
        return saved;
    }
}
