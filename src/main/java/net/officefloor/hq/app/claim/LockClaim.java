package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;

/** Locks the claim to the user opening its editor; the claim goes on. */
public class LockClaim {
    public Claim lock(@Val Claim claim, HttpServletRequest request, ClaimLocks locks) {
        locks.lock(claim.sheetId(), claim.id(), AuditLine.user(request));
        return claim;
    }
}
