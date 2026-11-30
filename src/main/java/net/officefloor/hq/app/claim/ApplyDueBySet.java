package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Sets the due-by of a DRAFT, OPEN or PENDING claim; a claim in any other status is refused. */
public class ApplyDueBySet {
    public void apply(@Val ValidDueBySet request, @Val Claim claim, ClaimRepository repository,
            Out<DueBySet> old, Out<ClaimResponse> response) throws InvalidClaimException {
        ClaimStatus status = claim.status();
        if (status != ClaimStatus.DRAFT && status != ClaimStatus.OPEN && status != ClaimStatus.PENDING) {
            throw new InvalidClaimException("Only a draft, open or pending claim can have its due-by set. This claim is "
                    + status.name().toLowerCase() + ".");
        }
        if (!repository.setDueBy(claim, request.dueBy())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        old.set(new DueBySet(claim.dueBy()));
        Claim changed = repository.find(claim.sheetId(), claim.id()).orElse(claim);
        response.set(ClaimResponse.from(changed, repository));
    }
}
