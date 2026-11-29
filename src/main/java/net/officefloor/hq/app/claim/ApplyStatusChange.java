package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Moves the claim to its new status, refusing a change its stored status does not allow. */
public class ApplyStatusChange {
    public void apply(@Val ValidStatusChange request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (!request.action().allowedFrom(claim.status())) {
            throw new InvalidClaimException(request.action().refusal + " This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        Claim changed = claim.withStatus(request.action().to);
        if (!repository.updateStatus(changed, claim.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(changed));
    }
}
