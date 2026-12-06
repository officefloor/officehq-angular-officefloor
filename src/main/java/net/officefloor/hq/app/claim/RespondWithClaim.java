package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the claim as it is after a change. */
public class RespondWithClaim {
    public void respond(@Parameter Claim claim, ClaimLog log, ClaimLocks locks, ClaimRepository repository, ClaimComments comments, ClaimLines lines, ClaimShares shares,
            ObjectResponse<ClaimResponse> response) {
        response.send(ClaimResponse.from(claim, log.lines(claim.sheetId(), claim.id()),
                locks.lockedBy(claim.sheetId(), claim.id()), repository.voidReason(claim.sheetId(), claim.id()),
                comments.lines(claim.sheetId(), claim.id())).withLines(lines.lines(claim.id()))
                .withPhotoProofs(repository.photoProofs(claim.id()))
                .withShares(shares.of(claim.sheetId(), claim.id()))
                .withReviewAssigned(repository.reviewAssigned(claim.sheetId(), claim.id())));
    }
}
