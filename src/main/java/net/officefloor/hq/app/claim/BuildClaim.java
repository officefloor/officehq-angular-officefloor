package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Adds the claim to the person (a blank date is the sheet's today); the stored claim goes to the next step. */
public class BuildClaim {
    public Claim build(@Val ValidClaim request, @Val Sheet sheet, @Val Person person, ClaimRepository repository) {
        return repository.insert(sheet.id(), person.id(), request.amountCents(),
                request.dateOr(sheet.todayDate()), request.note(), request.corrects());
    }
}
