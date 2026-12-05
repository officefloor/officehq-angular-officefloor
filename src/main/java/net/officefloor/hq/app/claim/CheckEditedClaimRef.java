package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Refuses an edit giving a reference another claim on the sheet already uses (compared without regard to case). */
public class CheckEditedClaimRef {
    public void check(@Val ValidClaim request, @Val Claim claim, ClaimRepository repository)
            throws InvalidClaimException {
        RefGuard.check(claim.sheetId(), request.ref(), claim.id(), repository);
    }
}
