package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Waives an open or pending claim's late charge on the sheet's today; a claim in any other status,
 * or one already waived, is refused.
 */
public class ApplyWaive {
    public void apply(@Val ValidWaive request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimException("Only an open or pending claim's late charge can be waived. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        if (repository.waivedOn(request.sheetId(), claim.id()) != null) {
            throw new InvalidClaimException("This claim's late charge is already waived.");
        }
        if (!repository.waive(claim, request.today())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(claim, repository));
    }
}
