package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new claim dated (blank = the sheet's today) inside a closed period. */
public class CheckNewClaimPeriod {
    public void check(@Val ValidClaim request, @Val Sheet sheet, PeriodRepository periods)
            throws ClaimInClosedPeriodException {
        ClosedPeriodGuard.check(sheet.id(), request.dateOr(sheet.todayDate()), periods);
    }
}
