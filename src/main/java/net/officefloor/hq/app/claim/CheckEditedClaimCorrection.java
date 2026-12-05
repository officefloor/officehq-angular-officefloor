package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Refuses an edit into a correction that does not name, by number, a SETTLED claim of the claim's person. */
public class CheckEditedClaimCorrection {
    public void check(@Val ValidClaim request, @Val Claim claim, ClaimRepository repository)
            throws InvalidClaimException {
        CorrectionGuard.check(request, claim.sheetId(), claim.personId(), repository, claim.id());
    }
}
