package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new claim dated (blank = the sheet's entry date, else its today) inside a closed period. */
public class CheckNewClaimPeriod {
    public void check(@Val ValidClaim request, @Val Sheet sheet, PeriodRepository periods,
            net.officefloor.hq.app.setting.SettingsRepository settings)
            throws ClaimInClosedPeriodException {
        ClosedPeriodGuard.check(sheet.id(), request.dateOr(settings.newClaimDate(sheet)), periods);
    }
}
