package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.plugin.variable.Val;

/** Refuses the edit of a claim whose editor another user has open (it is locked to them). */
public class CheckClaimUnlocked {
    public void check(@Val Claim claim, HttpServletRequest request, ClaimLocks locks) throws ClaimLockedException {
        String holder = locks.lockedBy(claim.sheetId(), claim.id());
        if (holder != null && !holder.equals(AuditLine.user(request))) {
            throw new ClaimLockedException("The claim is being edited by " + holder + "; try again once they are done.");
        }
    }
}
