package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new claim dated (blank = the sheet's today) after its person's retirement date. */
public class CheckNewClaimRetirement {
    public void check(@Val ValidClaim request, @Val Sheet sheet, @Val Person person)
            throws ClaimAfterRetirementException {
        RetirementGuard.check(person, request.dateOr(sheet.todayDate()));
    }
}
