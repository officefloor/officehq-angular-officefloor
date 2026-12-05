package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new correction that does not name, by number, a SETTLED claim of the same person. */
public class CheckNewClaimCorrection {
    public void check(@Val ValidClaim request, @Val Sheet sheet, @Val Person person, ClaimRepository repository)
            throws InvalidClaimException {
        CorrectionGuard.check(request, sheet.id(), person.id(), repository);
    }
}
