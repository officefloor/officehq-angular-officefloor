package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to VOID, refusing it when its status does not allow, and clears its stored number;
 * the claim goes on still carrying the number it had, for the audit.
 */
public class VoidClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        Claim voided = ClaimStatusChange.to(claim, ClaimStatus.VOID, repository);
        repository.clearNumber(voided.id());
        return voided;
    }
}
