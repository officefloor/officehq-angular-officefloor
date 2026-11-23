package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Set the grade's rate on the sheet, replacing any rate it had. */
public class ApplyRate {

    public void apply(@Val RateInput input, @Val Sheet sheet, RateRepository repository) {
        Rate rate = repository.findById(new Rate.Key(sheet.getId(), input.grade()))
                .orElseGet(() -> new Rate(sheet.getId(), input.grade(), input.pct()));
        rate.setPct(input.pct());
        repository.save(rate);
    }
}
