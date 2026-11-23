package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Set the grade's rate for its from-date on the sheet, replacing any rate it had for that from-date. */
public class ApplyRate {

    public void apply(@Val RateInput input, @Val Sheet sheet, RateRepository repository) {
        RateRules.set(input, sheet, repository);
    }
}
