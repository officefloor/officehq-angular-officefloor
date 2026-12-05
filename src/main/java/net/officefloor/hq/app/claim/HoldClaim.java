package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/**
 * Toggles an OPEN or PENDING claim's hold: holds it when not held, releases it when held. Refused (nothing written)
 * for a claim in any other status. The claim as it now is goes on.
 */
public class HoldClaim {
    public Claim apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimStatusException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimStatusException("Only an OPEN or PENDING claim can be held or released; this one is "
                    + claim.status() + ".");
        }
        boolean next = !claim.held();
        repository.setHeld(claim.id(), next);
        return claim.withHeld(next);
    }
}
