package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Makes the twelve monthly periods of a fiscal year (from the first of the sheet's fiscal start month in that year),
 * exactly as the period generator does: a month already named or overlapping a period is left out.
 */
public class ApplyGenerateFiscalYear {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidGenerateFiscalYear request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePeriodsResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        int start = repository.fiscalStartMonth(id);
        LocalDate from = FiscalYear.firstDay(request.year(), start);
        LocalDate to = FiscalYear.lastDay(request.year(), start);
        int made = ApplyGeneratePeriods.generate(id, from, to, user, audit, repository);
        result.set(new GeneratePeriodsResult(repository.find(id), made));
    }
}
