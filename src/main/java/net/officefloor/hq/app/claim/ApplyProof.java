package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Adds one proof to the claim; a settled or void claim is refused. */
public class ApplyProof {
    public void apply(@Val ValidProof request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (claim.status() == ClaimStatus.SETTLED || claim.status() == ClaimStatus.VOID
                || claim.status() == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A proof cannot be added to a " + claim.status().name().toLowerCase()
                    + " claim.");
        }
        if (!repository.addProof(claim, request.kind())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(claim.withProofAdded(), repository));
    }
}
