package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Releases the user's lock on the claim (a cancelled editor); another user's lock stays. */
public class ApplyUnlock {
    public void apply(@PathVariable("claimId") String claimId, @Val ValidLock request, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        Claim found = repository.find(request.sheetId(), id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet."));
        repository.unlock(found, request.user());
        response.set(ClaimResponse.from(found, repository)
                .withLockedBy(repository.lockedBy(found.sheetId(), found.id())));
    }
}
