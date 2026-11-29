package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Moves the claim to its new status, refusing a change its stored status does not allow. Opening a
 * claim gives it the sheet's next number and records who opened it, who then may not settle it; voiding keeps it (a number is never given again); settling keeps it and fixes its due.
 */
public class ApplyStatusChange {
    public void apply(@Val ValidStatusChange request, @Val Claim claim, ClaimRepository repository,
            net.officefloor.hq.app.setting.SettingRepository settings, Out<ClaimResponse> response) throws InvalidClaimException {
        ClaimStatus.Action action = request.action();
        if (!action.allowedFrom(claim.status())) {
            throw new InvalidClaimException(action.refusal + " This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        if (action == ClaimStatus.Action.SETTLE && request.user().equals(claim.openedBy())) {
            // Four eyes: whoever opened a claim needs someone else to settle it.
            throw new InvalidClaimException("You opened this claim, so someone else must settle it.");
        }
        if (action == ClaimStatus.Action.SETTLE) {
            // A clerk settles only a claim whose due is within the sheet's clerk limit (n/a is within any).
            java.math.BigDecimal limit = settings.clerkLimit(claim.sheetId());
            java.math.BigDecimal due = repository.due(claim);
            if (limit != null && due != null && due.compareTo(limit) > 0
                    && !net.officefloor.hq.app.setting.SettingRepository.STEWARD.equals(
                            settings.roleOf(claim.sheetId(), request.user()))) {
                throw new InvalidClaimException("This claim's due of " + due.toPlainString()
                        + " is above the clerk limit of " + limit.toPlainString() + ", so a steward must settle it.");
            }
        }
        Claim changed = claim.withStatus(action.to, claim.number());
        if (action == ClaimStatus.Action.SETTLE) {
            // Settling fixes the due it shows now (a stated claim's bound figure, else its due at the rate
            // it has now); with no figure (n/a) it stays live.
            // The late charge is frozen in with it.
            changed = changed.withSettledDue(repository.due(claim));
        }
        if (!repository.updateStatus(changed, claim.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        if (action == ClaimStatus.Action.OPEN) {
            // Numbered only once the claim is ours to open, so a refused opening never takes a number.
            changed = changed.withStatus(action.to, repository.nextNumber(claim.sheetId(), claim.date()))
                    .withOpenedBy(request.user());
            repository.updateNumber(changed);
        }
        response.set(ClaimResponse.from(changed));
    }
}
