package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses an edit that would date a claim after its person's retirement date. */
public class CheckEditedClaimRetirement {
    public void check(@Val ValidClaim request, @Val Claim claim, @Val Sheet sheet, PersonRepository people)
            throws ClaimAfterRetirementException {
        RetirementGuard.check(people.find(claim.sheetId(), claim.personId()), request.dateOr(sheet.todayDate()));
    }
}
