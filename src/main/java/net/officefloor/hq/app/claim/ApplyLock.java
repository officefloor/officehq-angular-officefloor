package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Locks the claim for the user; refused when another user's editor already holds it. */
public class ApplyLock {
    public void apply(@Val ValidLock request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (!repository.lock(claim, request.user())) {
            throw new InvalidClaimException(lockedRefusal(repository.lockedBy(claim.sheetId(), claim.id())));
        }
        response.set(ClaimResponse.from(claim, repository).withLockedBy(request.user()));
    }

    static String lockedRefusal(String by) {
        return "This claim is being edited by " + (by == null ? "another user" : by) + ": try again once they are done.";
    }
}
