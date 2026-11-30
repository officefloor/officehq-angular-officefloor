package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Cancels a claim's editor: releases the lock the user holds on it (another user's lock is left alone). */
public class ApplyClaimUnlock {
    public void apply(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @Val ClaimLock lock, ClaimRepository claims, Out<ClaimResponse> claim) throws ClaimNotFoundException {
        String id = sheetId.trim();
        long cid;
        try {
            cid = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(id, claimId);
        }
        claims.unlock(id, cid, lock.user());
        claim.set(claims.find(id, cid).orElseThrow(() -> new ClaimNotFoundException(id, claimId)));
    }
}
