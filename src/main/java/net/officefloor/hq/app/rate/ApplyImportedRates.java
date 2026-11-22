package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Set every imported rate in order, each exactly as the rate form would. */
public class ApplyImportedRates {
    public void apply(@Val ImportRatesChange change, RateRepository repository, SheetRepository sheets, Audit audit, Rollup rollup,
            Out<ImportRatesResponse> out) {
        for (RateChange rate : change.rates()) {
            ApplyRate.set(rate, repository, sheets, audit, rollup);
        }
        out.set(new ImportRatesResponse(change.rates().size()));
    }
}
