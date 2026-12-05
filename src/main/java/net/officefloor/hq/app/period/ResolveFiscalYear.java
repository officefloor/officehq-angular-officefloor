package net.officefloor.hq.app.period;

import java.time.LocalDate;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Turns a fiscal year into the dates the period generator covers: from the first day of the sheet's fiscal
 * start month in that year to the day before the same day a year on.
 */
public class ResolveFiscalYear {
    public void resolve(@Val FiscalYear year, @Val Sheet sheet, SettingsRepository settings,
            Out<ValidGeneratePeriods> body) {
        LocalDate from = LocalDate.of(year.year(), settings.fiscalStartMonth(sheet.id()), 1);
        body.set(new ValidGeneratePeriods(from, from.plusYears(1).minusDays(1)));
    }
}
