package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Moves a DRAFT claim to DELETED, refusing (nothing written) any other status; the claim as it now is goes on. */
public class DeleteClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        if (claim.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimStatusException("A " + claim.status() + " claim cannot be deleted; only a DRAFT can.");
        }
        return ClaimStatusChange.to(claim, ClaimStatus.DELETED, repository);
    }
}
