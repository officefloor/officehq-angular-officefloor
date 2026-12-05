package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Refuses a new claim whose reference is already used on the sheet (compared without regard to case). */
public class CheckNewClaimRef {
    public void check(@Val ValidClaim request, @Val Sheet sheet, ClaimRepository repository)
            throws InvalidClaimException {
        RefGuard.check(sheet.id(), request.ref(), null, repository);
    }
}
