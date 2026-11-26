package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/** Sets every validated rate in order, each exactly as the rate form would (replacing a rate for the same grade and
 *  from-date), in one transaction, and publishes the sheet and how many were set. */
public class ApplyImportRates {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidRates rates,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<ImportRatesResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        Sheet before = repository.find(id);
        for (ValidRate rate : rates.rates()) {
            repository.setRate(id, rate.grade(), rate.rate(), rate.from(), rate.to());
            audit.rateSet(id, user, rate.grade(), rate.rate(), rate.from(), rate.to());
            Sheet after = repository.find(id);
            audit.rollup(id, user, before, after);
            before = after;
        }
        result.set(new ImportRatesResult(before, rates.rates().size()));
    }
}
