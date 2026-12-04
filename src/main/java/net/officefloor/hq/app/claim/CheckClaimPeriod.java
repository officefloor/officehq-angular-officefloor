package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.plugin.variable.Val;

/** Refuses a change to a claim dated inside a closed period. */
public class CheckClaimPeriod {
    public void check(@Val Claim claim, PeriodRepository periods) throws ClaimInClosedPeriodException {
        ClosedPeriodGuard.check(claim.sheetId(), claim.date(), periods);
    }
}
