package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Moves the claim to OPEN, refusing it when its status does not allow; the claim as it now is goes on. */
public class OpenClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        return ClaimStatusChange.to(claim, ClaimStatus.OPEN, repository);
    }
}
