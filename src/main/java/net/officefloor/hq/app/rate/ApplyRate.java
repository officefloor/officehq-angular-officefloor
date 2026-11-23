package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Set the grade's rate for its from-date on the sheet, replacing any rate it had for that from-date. */
public class ApplyRate {

    public void apply(@Val RateInput input, @Val Sheet sheet, RateRepository repository) {
        Rate rate = repository.findRate(sheet.getId(), input.grade(), input.from())
                .orElseGet(() -> new Rate(sheet.getId(), input.grade(), input.from(), input.pct()));
        rate.setPct(input.pct());
        rate.setTo(input.to());
        repository.save(rate);
    }
}
