package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Loads the claim to re-date from the sheet; a claim not on the sheet, one whose due-by falls in a closed period, or a new
 * date after its person's retirement, is refused.
 */
public class LoadClaimForRedate {
    public void load(@PathVariable("claimId") String claimId, @Val ValidRedate request,
            ClaimRepository repository, net.officefloor.hq.app.period.PeriodRepository periods,
            Out<Claim> claim) throws InvalidClaimException {
        long id = ClaimIds.parse(claimId, "That claim is not on this sheet.");
        Claim found = repository.find(request.sheetId(), id)
                .orElseThrow(() -> new InvalidClaimException("That claim is not on this sheet."));
        refuse(request, found, repository, periods);
        claim.set(found);
    }

    /** Refuses a claim whose due-by falls in a closed period, or a new date after its person's retirement. */
    static void refuse(ValidRedate request, Claim found, ClaimRepository repository,
            net.officefloor.hq.app.period.PeriodRepository periods) throws InvalidClaimException {
        // A re-date leaves the due-by as it was fixed: the claim stays in its period.
        ClosedPeriods.refuse(periods, request.sheetId(), found.dueBy());
        RetiredPeople.refuse(repository, request.sheetId(), found.personId(), request.date());
    }
}
