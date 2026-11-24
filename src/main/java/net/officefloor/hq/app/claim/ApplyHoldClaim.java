package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;

/** Toggle an OPEN or PENDING claim's hold: a held claim is released, any other is held. A claim in
 *  any other status is refused, changing nothing.
 *  @return whether the claim is held now. */
public class ApplyHoldClaim {

    public Boolean apply(@Val Claim claim, ClaimRepository repository) throws InvalidClaimException {
        if (!claim.getStatus().isOpen()) {
            throw new InvalidClaimException("Only an OPEN or PENDING claim can be held or released; this one is "
                    + claim.getStatus() + ".");
        }
        claim.setHeld(!claim.isHeld());
        repository.save(claim);
        return claim.isHeld();
    }
}
