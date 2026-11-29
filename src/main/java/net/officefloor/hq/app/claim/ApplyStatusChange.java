package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to its new status, refusing a change its stored status does not allow. Opening a
 * claim gives it the sheet's next number; voiding clears it; settling keeps it.
 */
public class ApplyStatusChange {
    public void apply(@Val ValidStatusChange request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        ClaimStatus.Action action = request.action();
        if (!action.allowedFrom(claim.status())) {
            throw new InvalidClaimException(action.refusal + " This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        Claim changed = claim.withStatus(action.to, action == ClaimStatus.Action.VOID ? null : claim.number());
        if (!repository.updateStatus(changed, claim.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        if (action == ClaimStatus.Action.OPEN) {
            // Numbered only once the claim is ours to open, so a refused opening never takes a number.
            changed = changed.withStatus(action.to, repository.nextNumber(claim.sheetId()));
            repository.updateNumber(changed);
        }
        response.set(ClaimResponse.from(changed));
    }
}
