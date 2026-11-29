package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Defers an open claim until the date, unbinding it from any statement; a claim that is not open is refused. */
public class ApplyDefer {
    public void apply(@Val ValidDefer request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (claim.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimException("Only an open claim can be deferred. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        Claim deferred = claim.withDeferredUntil(request.until());
        if (!repository.defer(deferred)) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(deferred, repository));
    }
}
