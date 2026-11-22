package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Close a claim's editor without saving: release the lock the user holds on it (nothing else changes). */
public class ApplyClaimUnlock {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimLockChange change, ClaimRepository claims,
            Out<Claim> claimOut) throws ClaimNotFoundException {
        long id = parse(claimId);
        claims.find(change.sheetId(), id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        claims.unlock(change.sheetId(), id, change.user());
        claimOut.set(claims.find(change.sheetId(), id).orElseThrow());
    }

    static long parse(String claimId) throws ClaimNotFoundException {
        try {
            return Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
    }
}
