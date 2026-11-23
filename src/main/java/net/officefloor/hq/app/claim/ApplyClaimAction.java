package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.plugin.variable.Val;

/** Change the claim's status, refusing a change its current status does not allow. */
public class ApplyClaimAction {

    public void apply(@Val ClaimAction action, @Val Claim claim, ClaimRepository repository)
            throws InvalidClaimException {
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        claim.setStatus(action.to());
        repository.save(claim);
    }
}
