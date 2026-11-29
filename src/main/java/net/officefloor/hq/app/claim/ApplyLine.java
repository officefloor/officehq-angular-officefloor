package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the line to a draft claim not locked by another user, and gives the claim the amount of its lines
 * (quantities times unit amounts added up). Adding a line counts as editing the claim.
 */
public class ApplyLine {
    public void apply(@Val ValidLine request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (claim.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a draft claim can have lines added. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        String lockedBy = repository.lockedBy(claim.sheetId(), claim.id());
        if (lockedBy != null && !lockedBy.equals(request.user())) {
            throw new InvalidClaimException(ApplyLock.lockedRefusal(lockedBy));
        }
        if (!repository.addLine(claim, request.label(), request.qty(), request.unit())) {
            // Opened, settled or voided by someone else since it was read.
            throw new InvalidClaimException(ApplyClaim.refusal(repository.find(claim.sheetId(), claim.id())
                    .map(Claim::status).orElse(ClaimStatus.VOID)));
        }
        repository.markEdited(claim.sheetId(), claim.id(), request.user());
        Claim lined = repository.find(claim.sheetId(), claim.id()).orElseThrow();
        response.set(ClaimResponse.from(lined, repository)
                .withLockedBy(repository.locksOf(claim.sheetId()).get(claim.id())));
    }
}
