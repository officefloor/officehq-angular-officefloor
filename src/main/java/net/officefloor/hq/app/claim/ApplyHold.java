package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Toggles the hold on an open or pending claim: holds it when it is not held, releases it when it is.
 * A claim in any other status is refused.
 */
public class ApplyHold {
    public void apply(@Val ValidHold request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimException("Only an open or pending claim can be held or released. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        Claim changed = claim.withHeld(!claim.held());
        if (!repository.setHeld(claim, changed.held())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(changed, repository));
    }
}
