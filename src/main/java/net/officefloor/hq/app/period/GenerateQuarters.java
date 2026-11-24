package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Make the four calendar quarters of the year as periods named yyyy-Q1 to yyyy-Q4, each as the period
 *  form adds it (no cap). A quarter whose name is already a period, or whose days overlap a period of
 *  the sheet, is left out; the others are made, each written as PERIOD_ADDED in quarter order. */
public class GenerateQuarters {

    public void generate(@Val QuarterYear year, @Val Sheet sheet, PeriodRepository repository, Audit audit,
            HttpServletRequest http, Out<GeneratePeriodsResult> resultOut) {
        repository.lockSheet(sheet.getId());
        List<Period> periods = new ArrayList<>(repository.findBySheetIdOrderByFromAsc(sheet.getId()));
        List<Period> made = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            String name = year.year() + "-Q" + q;
            LocalDate start = LocalDate.of(year.year(), (q - 1) * 3 + 1, 1);
            LocalDate end = start.plusMonths(3).minusDays(1);
            boolean taken = periods.stream().anyMatch(p -> p.getName().equals(name) || p.overlaps(start, end));
            if (taken) {
                continue;
            }
            Period period = repository.save(new Period(sheet.getId(), name, start, end));
            periods.add(period);
            made.add(period);
        }
        repository.flush(); // a refused write fails here, before anything is audited
        String user = Audit.user(http);
        for (Period p : made) {
            audit.change("PERIOD_ADDED", sheet.getId(), user, "period=" + p.getName(), "from=" + p.getFrom(),
                    "to=" + p.getTo());
        }
        resultOut.set(new GeneratePeriodsResult(made.size()));
    }
}
