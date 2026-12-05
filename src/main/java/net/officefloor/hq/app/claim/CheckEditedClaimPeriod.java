package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Refuses an edit of a claim whose due-by falls inside a closed period. An edit leaves the due-by (fixed at
 * creation) as it is, so the claim stays in its period whatever its new date.
 */
public class CheckEditedClaimPeriod {
    public void check(@Val Claim claim, PeriodRepository periods) throws ClaimInClosedPeriodException {
        ClosedPeriodGuard.check(claim.sheetId(), claim.dueBy(), periods);
    }
}
