package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/lock: open a claim's editor, locking the claim for other
 * users, and answer with the claim as stored now. Refused, taking no lock, for a claim that is not a
 * draft, is dated in a closed period, or whose lock another user holds.
 */
public class LockClaim {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            ClaimStore store, ClaimLockStore locks, PeriodStore periods,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        Claim claim = store.find(sheet, id);
        if (claim == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        if (!ClaimStatus.DRAFT.equals(claim.status())) {
            throw new ClaimNotDraftException();
        }
        periods.refuseIfClosed(sheet, java.time.LocalDate.parse(claim.dueBy()));
        String holder = locks.holder(sheet, id);
        if (holder != null && !holder.equals(by)) {
            throw new ClaimLockedException(holder);
        }
        locks.lock(sheet, claim, by);
        response.send(claim);
    }
}
