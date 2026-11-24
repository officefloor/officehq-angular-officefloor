package net.officefloor.hq.app.claim;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/unlock: cancel a claim's editor, releasing the lock the
 * user holds on it (nothing changes when they hold none). Writes no audit record.
 */
public class UnlockClaim {
    public void unlock(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimLockRequest request, ClaimStore store, ObjectResponse<Claim> response)
            throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        long id = id(claimId);
        if (store.find(sheet, id) == null) throw new InvalidClaimException("No such claim on this sheet.");
        store.unlock(sheet, id, user);
        response.send(store.find(sheet, id));
    }

    static long id(String claimId) throws InvalidClaimException {
        try {
            return Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
    }
}
