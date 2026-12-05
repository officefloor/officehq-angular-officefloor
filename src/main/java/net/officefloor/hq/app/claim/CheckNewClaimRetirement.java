package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new claim dated (blank = the sheet's entry date, else its today) after its person's retirement date. */
public class CheckNewClaimRetirement {
    public void check(@Val ValidClaim request, @Val Sheet sheet, @Val Person person,
            net.officefloor.hq.app.setting.SettingsRepository settings)
            throws ClaimAfterRetirementException {
        RetirementGuard.check(person, request.dateOr(settings.newClaimDate(sheet)));
    }
}
