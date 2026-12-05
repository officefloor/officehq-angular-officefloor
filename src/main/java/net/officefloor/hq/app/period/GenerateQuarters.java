package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds the year's four calendar quarters as periods named yyyy-Q1 to yyyy-Q4, each as the period form adds
 * it (no cap), auditing each as PERIOD_ADDED. A quarter whose name is already a period (ignoring case) or
 * whose days overlap a period on the sheet is left out.
 */
public class GenerateQuarters {
    public List<Period> generate(@Val QuarterYear year, @Val Sheet sheet, PeriodRepository repository,
            HttpServletRequest http, Audit audit) {
        repository.lockSheet(sheet.id());
        List<Period> existing = new ArrayList<>(repository.list(sheet.id()));
        List<Period> made = new ArrayList<>();
        String user = AuditLine.user(http);
        for (int q = 1; q <= 4; q++) {
            String name = String.format("%04d-Q%d", year.year(), q);
            LocalDate start = LocalDate.of(year.year(), (q - 1) * 3 + 1, 1);
            LocalDate end = start.plusMonths(3).minusDays(1);
            String lower = name.toLowerCase(Locale.ROOT);
            boolean clash = existing.stream().anyMatch(p -> p.name().toLowerCase(Locale.ROOT).equals(lower)
                    || p.overlaps(start, end));
            if (clash) continue;
            Period period = repository.add(sheet.id(), new ValidPeriod(name, start, end, null));
            audit.record(AuditLine.of("PERIOD_ADDED", sheet.id(), user,
                    "period=" + period.name(), "from=" + period.from(), "to=" + period.to()));
            existing.add(period);
            made.add(period);
        }
        return made;
    }
}
