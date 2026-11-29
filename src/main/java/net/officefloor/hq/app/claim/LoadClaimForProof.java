package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Loads the claim to add a proof to from the sheet; a claim not on the sheet, or in a closed period, is refused. */
public class LoadClaimForProof {
    public void load(@PathVariable("claimId") String claimId, @Val ValidProof request,
            ClaimRepository repository, net.officefloor.hq.app.period.PeriodRepository periods,
            Out<Claim> claim) throws InvalidClaimException {
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        Claim found = repository.find(request.sheetId(), id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet."));
        ClosedPeriods.refuse(periods, request.sheetId(), found.dueBy());
        claim.set(found);
    }
}
