package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads the claim whose late charge is waived; a claim not on the sheet is refused. */
public class LoadClaimForWaive {
    public void load(@PathVariable("claimId") String claimId, @Val ValidWaive request,
            ClaimRepository repository, Out<Claim> claim) throws InvalidClaimException {
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        claim.set(repository.find(request.sheetId(), id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet.")));
    }
}
