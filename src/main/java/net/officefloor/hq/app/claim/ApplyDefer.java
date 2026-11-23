package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Defer an OPEN claim until a date after the sheet's today. A claim that is not OPEN, a date not
 *  after the sheet's today, or a claim whose due-by falls inside a closed period is refused, changing nothing. */
public class ApplyDefer {

    public void apply(@Val Deferral deferral, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            PeriodRepository periods) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "deferred", ClaimResponse.dueBy(claim, sheet));
        if (claim.getStatus() != ClaimStatus.OPEN) {
            throw new InvalidClaimException("Only an OPEN claim can be deferred; this one is " + claim.getStatus() + ".");
        }
        if (sheet.getToday() == null || !deferral.until().isAfter(sheet.getToday())) {
            throw new InvalidClaimException("A claim can be deferred only to a date after the sheet's today.");
        }
        claim.setDeferredUntil(deferral.until());
        repository.save(claim);
    }
}
