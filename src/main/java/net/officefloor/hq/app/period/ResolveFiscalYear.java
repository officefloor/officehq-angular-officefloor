package net.officefloor.hq.app.period;

import java.time.LocalDate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Turn the fiscal year into the dates its twelve months span, from the first of the sheet's fiscal
 *  year start month in its year, for the period generator. */
public class ResolveFiscalYear {

    public void resolve(@Val FiscalYear fiscalYear, @Val Sheet sheet, Out<GeneratePeriodsInput> body) {
        LocalDate from = LocalDate.of(fiscalYear.year(), sheet.getFiscalStartMonth(), 1);
        body.set(new GeneratePeriodsInput(from, from.plusYears(1).minusDays(1)));
    }
}
