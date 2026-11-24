package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Set the grade's rate for its from-date on the sheet, keeping any rate it had for that
 *  from-date as an older version. */
public class ApplyRate {

    public void apply(@Val RateInput input, @Val Sheet sheet, RateRepository repository,
            RateVersionRepository versions, net.officefloor.hq.app.claim.ClaimRepository claims)
            throws InvalidRateException {
        RateRules.requireGrade(sheet, input.grade());
        RateRules.set(input, sheet, repository, versions, claims);
    }
}
