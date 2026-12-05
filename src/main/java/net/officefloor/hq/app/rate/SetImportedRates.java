package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Figures;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Sets each checked rate, in order, exactly as the rate form sets one: replacing a rate for the same grade and
 * from-date, auditing RATE_SET and then the figures it moved (ROLLUP, TOTALS). How many were set goes on.
 */
public class SetImportedRates {
    public RateImportResponse set(@Val ImportedRates imported, @Val Sheet sheet, RateRepository repository,
            Rollup rollup, HttpServletRequest request, Audit audit) {
        String user = AuditLine.user(request);
        RecordRateSet recorder = new RecordRateSet();
        for (ValidRate r : imported.rates()) {
            Figures before = rollup.figures(sheet.id());
            Rate rate = repository.set(sheet.id(), r.grade(), r.basisPoints(), r.from(), r.to());
            recorder.record(rate, request, audit);
            rollup.record(sheet.id(), user, before);
        }
        return new RateImportResponse(imported.rates().size());
    }
}
