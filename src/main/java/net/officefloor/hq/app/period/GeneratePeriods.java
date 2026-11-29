package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Stores one period per month, first to last day, named yyyy-mm; a month whose name is taken or whose days
 * overlap a period on the sheet (including one made earlier in this generate) is left out.
 */
public class GeneratePeriods {
    public void generate(@Val ValidGenerate request, PeriodRepository repository, Out<GeneratedPeriods> made) {
        List<Period> periods = new ArrayList<>();
        for (YearMonth month = request.first(); !month.isAfter(request.last()); month = month.plusMonths(1)) {
            String name = month.toString();
            LocalDate from = month.atDay(1);
            LocalDate to = month.atEndOfMonth();
            if (repository.nameTaken(request.sheetId(), name) || repository.overlaps(request.sheetId(), from, to)) {
                continue;
            }
            periods.add(repository.add(request.sheetId(), name, from, to, request.user()));
        }
        made.set(new GeneratedPeriods(List.copyOf(periods)));
    }
}
