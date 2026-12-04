package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to VOID, refusing it when its status does not allow; the claim keeps the number it had
 * (a number is never reused) and goes on to the next step.
 */
public class VoidClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        return ClaimStatusChange.to(claim, ClaimStatus.VOID, repository);
    }
}
