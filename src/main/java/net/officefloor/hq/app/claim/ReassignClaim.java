package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/person: a user the permission matrix allows (stewards by default) moves a DRAFT, OPEN or PENDING claim to
 * another person on the sheet, audits it (CLAIM_REASSIGNED, then the roll-up) and answers with it. The claim
 * keeps its number and date, loses any figure a statement bound it to and is listed first under its new
 * person. Refused, writing nothing, for a role the permission matrix does not allow, a settled or voided claim, or a claim dated
 * in a closed period.
 */
public class ReassignClaim {
    public void reassign(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ReassignRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (request == null || request.personId() == null) {
            throw new InvalidSheetRequestException("Choose the person to move the claim to.");
        }
        if (!settings.allowed(sheet, by, "reassign")) {
            throw new InvalidSheetRequestException("Your role (" + settings.role(sheet, by)
                    + ") may not move a claim to another person.");
        }
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Moved moved = store.move(sheet, id, request.personId());
        Claim after = moved.after();
        String from = store.personName(sheet, moved.before().personId());
        String to = store.personName(sheet, after.personId());
        audit.record("CLAIM_REASSIGNED sheet=" + sheet + " by=" + by + " person=" + to + " amount=" + after.amount()
                + " date=" + after.date() + (after.number() != null ? " number=" + after.number() : "") + " from="
                + from + " to=" + to);
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
