package net.officefloor.hq.app.quickadd;

import java.time.LocalDate;
import net.officefloor.hq.app.claim.ClaimInClosedPeriodException;
import net.officefloor.hq.app.claim.ValidClaim;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Refuses a quick-add whose claim's due-by — its date plus the terms it would get (those of the named person,
 * else of a new person of the sheet's default grade) — falls inside a closed period. Runs before the person is added.
 */
public class CheckQuickAddPeriod {
    public void check(@Val QuickAddName name, @Val ValidClaim request, @Val Sheet sheet, PersonRepository people,
            PeriodRepository periods, SettingsRepository settings, net.officefloor.hq.app.holiday.HolidayRepository holidays) throws ClaimInClosedPeriodException {
        LocalDate date = request.dateOr(settings.newClaimDate(sheet));
        Person found = people.findByName(sheet.id(), name.name());
        int terms = found != null ? found.termsForNewClaim(settings)
                : settings.termsFor(sheet.id(), settings.defaultGradeOrA(sheet.id()), sheet.todayDate());
        LocalDate dueBy = holidays.dueBy(sheet.id(), date, terms);
        Period closed = periods.closedContaining(sheet.id(), dueBy);
        if (closed != null) {
            throw new ClaimInClosedPeriodException("The claim's due-by " + dueBy + " is in closed period "
                    + closed.name() + ".");
        }
    }
}
