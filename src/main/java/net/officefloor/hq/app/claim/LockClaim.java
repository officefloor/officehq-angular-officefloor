package net.officefloor.hq.app.claim;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Open a claim's editor: lock the claim for the signed-in user. A claim that cannot be edited (not
 *  a DRAFT, or whose due-by falls inside a closed period) or that another user's open editor locks is refused,
 *  changing nothing. Opening it again by the user who holds the lock keeps the lock. */
public class LockClaim {

    public void lock(@Val Claim claim, @Val Sheet sheet, ClaimRepository repository, PeriodRepository periods,
            HttpServletRequest http) throws InvalidClaimException {
        ClosedPeriods.refuseIfClosed(periods, sheet.getId(), "edited", ClaimResponse.dueBy(claim, sheet));
        if (claim.getStatus() != ClaimStatus.DRAFT) {
            throw new InvalidClaimException("Only a draft claim can be edited; void it and add a new one.");
        }
        String user = Audit.user(http);
        if (claim.isLockedByOther(user)) {
            throw new InvalidClaimException("The claim is being edited by " + claim.getLockedBy() + ".");
        }
        claim.setLockedBy(user);
        repository.save(claim);
    }
}
