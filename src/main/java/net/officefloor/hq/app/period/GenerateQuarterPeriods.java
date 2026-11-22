package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Make the four calendar quarters of a year, named yyyy-Q1..yyyy-Q4, each as the period form adds it, and record each.
 * A quarter whose name is taken or whose days overlap a period is left out.
 */
public class GenerateQuarterPeriods {
    public void generate(@Val PeriodGenerateQuarters change, PeriodRepository repository, Audit audit,
            Out<PeriodGenerated> out) {
        repository.lockSheet(change.sheetId());
        List<PeriodResponse> made = new ArrayList<>();
        for (int q = 1; q <= 4; q++) {
            String name = String.format("%04d-Q%d", change.year(), q);
            LocalDate from = LocalDate.of(change.year(), (q - 1) * 3 + 1, 1);
            LocalDate to = from.plusMonths(3).minusDays(1);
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
