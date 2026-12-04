package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses an edit of a claim dated inside a closed period, or one that would move it into a closed period. */
public class CheckEditedClaimPeriod {
    public void check(@Val ValidClaim request, @Val Claim claim, @Val Sheet sheet, PeriodRepository periods)
            throws ClaimInClosedPeriodException {
        ClosedPeriodGuard.check(claim.sheetId(), claim.date(), periods);
        ClosedPeriodGuard.check(claim.sheetId(), request.dateOr(sheet.todayDate()), periods);
    }
}
