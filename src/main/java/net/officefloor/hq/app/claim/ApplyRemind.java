package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Reminds an open or pending claim on the sheet's today; a claim in any other status, or one already
 * reminded on the sheet's today, is refused.
 */
public class ApplyRemind {
    public void apply(@Val ValidRemind request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (!claim.status().isOpen()) {
            throw new InvalidClaimException("Only an open or pending claim can be reminded. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        LocalDate last = repository.remindedOn(request.sheetId(), claim.id());
        if (request.today().equals(last)) {
            throw new InvalidClaimException("This claim was already reminded today (" + request.today() + ").");
        }
        if (!repository.remind(claim, request.today())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        response.set(ClaimResponse.from(claim, repository));
    }
}
