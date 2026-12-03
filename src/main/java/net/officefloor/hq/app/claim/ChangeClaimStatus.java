package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/status: open, settle, void, approve or reject a claim, audit it
 * and answer with it. A clerk's settle above the clerk limit makes the claim PENDING; a steward who did not
 * open it approves it (SETTLED), or any steward rejects it with a reason (OPEN again). A change its current
 * status or the user's role does not allow is refused and writes nothing.
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimStore store, PeriodStore periods,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            net.officefloor.hq.app.person.WatchStore watches,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String action = request == null || request.action() == null ? ""
                : request.action().trim().toLowerCase(Locale.ROOT);
        ClaimStatus.Transition transition = ClaimStatus.transition(action);
        if (transition == null) {
            throw new InvalidSheetRequestException("Choose open, settle, void, approve or reject.");
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (action.equals("reject") && reason.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a reason to reject the claim.");
        }
        Claim existing = store.find(sheet, id);
        if (existing != null) {
            periods.refuseIfClosed(sheet, java.time.LocalDate.parse(existing.dueBy()));
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Changed change = store.changeStatus(sheet, id, transition, SignedInUser.name(user));
        Claim changed = change.after();
        String event = change.made().event();
        String person = store.personName(sheet, changed.personId());
        String line = ClaimAudit.statusLine(event, sheet, SignedInUser.name(user), person, changed, reason);
        if (ClaimStatus.SETTLED.equals(change.before().status()) && ClaimStatus.VOID.equals(changed.status())) {
            // a voided settlement reverses its frozen figure
            line += " reversed=" + (change.before().due() != null ? change.before().due() : "n/a");
        }
        audit.record(line);
        if (ClaimStatus.SETTLED.equals(changed.status())) {
            Notify.watchers(audit, watches, sheet, SignedInUser.name(user), person, changed);
        }
        rollup.report(sheet, SignedInUser.name(user), before);
        response.send(changed);
    }
}
