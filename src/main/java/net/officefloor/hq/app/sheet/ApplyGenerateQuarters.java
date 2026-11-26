package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.YearMonth;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Makes the four calendar quarters of a year, named yyyy-Q1 to yyyy-Q4, each as the period form would add it
 * (no cap): a quarter whose name is already a period, or whose days overlap a period of the sheet, is left out; the
 * others are still made, each audited as PERIOD_ADDED. The sheet's row is locked first so two users generating at
 * once cannot both pass the checks.
 */
public class ApplyGenerateQuarters {
    public void apply(@PathVariable("sheetId") String sheetId, @Val ValidGenerateQuarters request,
            @HttpHeaderParameter(SheetAudit.USER_HEADER) String user, SheetAudit audit, SheetRepository repository,
            Out<GeneratePeriodsResult> result) throws InvalidSheetIdException {
        String id = SheetIds.valid(sheetId);
        repository.ensure(id);
        repository.lockSheet(id);
        int made = 0;
        for (int q = 1; q <= 4; q++) {
            String name = request.year() + "-Q" + q;
            LocalDate from = LocalDate.of(request.year(), (q - 1) * 3 + 1, 1);
            LocalDate to = YearMonth.of(request.year(), q * 3).atEndOfMonth();
            if (repository.periodNameInUse(id, name) || repository.overlappingPeriod(id, from, to) != null) {
                continue;
            }
            repository.addPeriod(id, name, from, to, null);
            audit.periodAdded(id, user, name, from, to, null);
            made++;
        }
        result.set(new GeneratePeriodsResult(repository.find(id), made));
    }
}
