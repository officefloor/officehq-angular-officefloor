package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Make one period per calendar month from the from-date's month to the to-date's month, each from the first to the last
 * day of its month, named yyyy-mm, and record each. A month whose name is taken or whose days overlap a period is left out.
 */
public class GeneratePeriods {
    public void generate(@Val PeriodGenerate change, PeriodRepository repository, Audit audit, Out<PeriodGenerated> out) {
        repository.lockSheet(change.sheetId());
        List<PeriodResponse> made = new ArrayList<>();
        YearMonth last = YearMonth.from(change.to());
        for (YearMonth m = YearMonth.from(change.from()); !m.isAfter(last); m = m.plusMonths(1)) {
            String name = String.format("%04d-%02d", m.getYear(), m.getMonthValue());
            LocalDate from = m.atDay(1);
            LocalDate to = m.atEndOfMonth();
            if (repository.find(change.sheetId(), name).isPresent() || repository.overlaps(change.sheetId(), from, to)) {
                continue;
            }
            repository.insert(change.sheetId(), name, from, to);
            Period period = repository.find(change.sheetId(), name).orElseThrow();
            audit.record("PERIOD_ADDED sheet=" + change.sheetId() + " by=" + change.user()
                    + " period=" + period.name() + " from=" + period.from() + " to=" + period.to());
            made.add(PeriodResponse.from(period));
        }
        out.set(new PeriodGenerated(made.size(), List.copyOf(made)));
    }
}
