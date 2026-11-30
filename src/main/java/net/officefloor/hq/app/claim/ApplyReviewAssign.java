package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Assigns the review of a REVIEW claim to the user; a claim in any other status is refused. */
public class ApplyReviewAssign {
    public void apply(@Val ValidReviewAssign request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (claim.status() != ClaimStatus.REVIEW) {
            throw new InvalidClaimException("Only a claim in review can be assigned for review. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        if (!repository.setReviewAssigned(claim, request.assignee())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(claim, repository));
    }
}
