package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Refuses a new claim whose due-by — its date (blank = the sheet's entry date, else its today) plus the terms it
 * would get — falls inside a closed period.
 */
public class CheckNewClaimPeriod {
    public void check(@Val ValidClaim request, @Val Sheet sheet, @Val Person person, PeriodRepository periods,
            SettingsRepository settings, net.officefloor.hq.app.holiday.HolidayRepository holidays) throws ClaimInClosedPeriodException {
        LocalDate date = request.dateOr(settings.newClaimDate(sheet));
        ClosedPeriodGuard.check(sheet.id(), holidays.dueBy(sheet.id(), date, person.termsForNewClaim(settings)), periods);
    }
}
