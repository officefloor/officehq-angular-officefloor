package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Shares the claim with another person on the sheet. A settled, void or deleted claim, the claim's own
 * person, a person already holding a share, or shares totalling more than 100.00 are refused.
 */
public class ApplyShare {
    public void apply(@Val ValidShare request, @Val Claim claim, ClaimRepository repository,
            Out<ClaimResponse> response) throws InvalidClaimException {
        if (claim.status() == ClaimStatus.SETTLED || claim.status() == ClaimStatus.VOID
                || claim.status() == ClaimStatus.DELETED) {
            throw new InvalidClaimException("A " + claim.status().name().toLowerCase() + " claim cannot be shared.");
        }
        if (!repository.personOnSheet(request.sheetId(), request.personId())) {
            throw new InvalidClaimException("That person is not on this sheet.");
        }
        if (request.personId() == claim.personId()) {
            throw new InvalidClaimException("A claim cannot be shared with its own person.");
        }
        BigDecimal total = request.share();
        for (ClaimShare held : repository.sharesOf(request.sheetId(), claim.id())) {
            if (held.personId() == request.personId()) {
                throw new InvalidClaimException("That person already holds a share of this claim.");
            }
            total = total.add(new BigDecimal(held.share()));
        }
        if (total.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidClaimException("A claim's shares cannot total more than 100.00.");
        }
        repository.share(claim, request.personId(), request.share());
        response.set(ClaimResponse.from(claim, repository));
    }
}
