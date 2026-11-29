package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Sets each checked line's rate, in the order pasted, in the one transaction, exactly as the rate form
 * would: replacing any rate for the same grade and from-date, then its RATE_SET record and the rollup
 * it moved. Every line has already passed every rule, so only an import that goes through is recorded.
 */
public class SaveImportedRates {
    public void save(@Val ValidRateImport request, RateRepository repository, Audit audit, Rollup rollup,
            Out<ImportedRates> imported) {
        for (ValidRate line : request.rates()) {
            Rate rate = repository.set(line.sheetId(), line.grade(), line.pct(), line.from(), line.to(), line.user());
            RecordRateSet.write(line.user(), rate, audit, rollup);
        }
        imported.set(new ImportedRates(request.rates().size()));
    }
}
