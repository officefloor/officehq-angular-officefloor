package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Stores one period per calendar quarter from the first month to the last, named yyyy-Qn, first to last day
 * of the quarter; a quarter whose name is taken or whose days overlap a period on the sheet is left out, as
 * the period form would refuse it.
 */
public class GenerateQuarters {
    public void generate(@Val ValidGenerate request, PeriodRepository repository, Out<GeneratedPeriods> made) {
        List<Period> periods = new ArrayList<>();
        for (YearMonth start = request.first(); !start.isAfter(request.last()); start = start.plusMonths(3)) {
            String name = start.getYear() + "-Q" + ((start.getMonthValue() - 1) / 3 + 1);
            LocalDate from = start.atDay(1);
            LocalDate to = start.plusMonths(2).atEndOfMonth();
            if (repository.nameTaken(request.sheetId(), name) || repository.overlaps(request.sheetId(), from, to)) {
                continue;
            }
            periods.add(repository.add(request.sheetId(), name, from, to, request.user()));
        }
        made.set(new GeneratedPeriods(List.copyOf(periods)));
    }
}
