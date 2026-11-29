package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Loads the claim whose editor is opened; a claim not on the sheet, in a closed period, or not a
 * draft cannot be edited and is refused.
 */
public class LoadClaimForLock {
    public void load(@PathVariable("claimId") String claimId, @Val ValidLock request,
            ClaimRepository repository, net.officefloor.hq.app.period.PeriodRepository periods,
            Out<Claim> claim) throws InvalidClaimException {
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        Claim found = repository.find(request.sheetId(), id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet."));
        if (found.status() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException(ApplyClaim.refusal(found.status()));
        }
        ClosedPeriods.refuse(periods, request.sheetId(), found.dueBy());
        claim.set(found);
    }
}
