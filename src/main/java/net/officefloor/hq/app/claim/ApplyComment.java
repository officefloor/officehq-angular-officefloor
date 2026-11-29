package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Adds the comment to the claim, written by the user on the sheet's today; a claim of any status may be commented. */
public class ApplyComment {
    public void apply(@Val ValidComment request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) {
        repository.addComment(claim, request.user(), request.text());
        response.set(ClaimResponse.from(claim, repository).withLockedBy(repository.locksOf(claim.sheetId()).get(claim.id())));
    }
}
