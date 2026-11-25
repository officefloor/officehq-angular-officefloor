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

/** PUT /api/sheets/{sheetId}/claims/{claimId}: change a DRAFT claim's amount, date and note. */
public class EditClaim {
    public void edit(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimRequest request, SheetStore sheets, ClaimStore store, Audit audit, Rollup rollup, PeriodStore periods,
            PersonStore people, SettingsStore roles, ObjectResponse<Claim> response) throws InvalidClaimException {
        response.send(edit(sheetId, claimId, request, sheets, store, audit, rollup, periods, people, roles));
    }

    /** Edit a claim by every rule of the claim form; the claim as stored. */
    static Claim edit(String sheetId, String claimId, ClaimRequest request, SheetStore sheets, ClaimStore store,
            Audit audit, Rollup rollup, PeriodStore periods, PersonStore people, SettingsStore roles)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        LocalDate today = sheets.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        ClaimInput in = ClaimInput.of(request, today);
        if (roles.viewer(sheet, in.user())) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (roles.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim was = store.find(sheet, id);
        if (was == null) throw new InvalidClaimException("No such claim on this sheet.");
        if (!"DRAFT".equals(was.status()))
            throw new InvalidClaimException("Only a draft claim can be edited; void it and add a new one.");
        ClaimGuard.notLockedByOther(was, in.user());
        ClaimGuard.notClosed(periods, sheet, was);
        // a claim with lines takes its amount from them: an edit may not type another
        if (!was.lines().isEmpty() && in.cents() != ClaimLines.total(was.lines()))
            throw new InvalidClaimException("This claim's amount is the total of its lines (" + was.amount() + "); add a line instead.");
        // an edit may not leave the claim dated after its person's retirement
        ClaimGuard.notAfterRetirement(people, sheet, was.personId(), in.date());
        ClaimGuard.corrects(store, sheet, was.personId(), in, id);
        ClaimGuard.refFree(store, sheet, in, id);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        Claim saved = store.update(sheet, id, in);
        if (saved == null)
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        audit.change("CLAIM_EDITED", sheet, in.user(), saved.auditFields(store.personName(sheet, saved.personId())));
        rollup.audit(sheet, in.user(), before);
        return saved;
    }
}
