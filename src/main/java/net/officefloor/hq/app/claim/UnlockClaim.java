package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;

/** Cancelling the claim's editor releases the lock the user holds on it; the claim goes on. */
public class UnlockClaim {
    public Claim unlock(@Val Claim claim, HttpServletRequest request, ClaimLocks locks) {
        locks.releaseHeld(claim.sheetId(), claim.id(), AuditLine.user(request));
        return claim;
    }
}
