package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Refuses the edit of a claim that is not a DRAFT: an OPEN claim is changed by voiding it and adding a new one. */
public class CheckClaimEditable {
    public void check(@Val Claim claim) throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException(
                    "A " + claim.status() + " claim cannot be edited; only a DRAFT can. To change it, void it and add a new one.");
        }
    }
}
