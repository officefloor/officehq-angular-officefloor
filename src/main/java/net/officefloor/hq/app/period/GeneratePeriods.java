package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/**
 * Adds one period per calendar month from the from-date's month to the to-date's month, each from the first
 * to the last day of its month and named yyyy-mm, auditing each as PERIOD_ADDED. A month whose name is
 * already a period (ignoring case) or whose days overlap a period on the sheet is left out. A to-date before
 * the from-date is refused, writing nothing.
 */
public class GeneratePeriods {
    public List<Period> generate(@Val ValidGeneratePeriods request, @Val Sheet sheet, PeriodRepository repository,
            HttpServletRequest http, Audit audit) throws InvalidPeriodException {
        LocalDate from = request.from() == null ? sheet.todayDate() : request.from();
        LocalDate to = request.to() == null ? sheet.todayDate() : request.to();
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        }
        repository.lockSheet(sheet.id());
        List<Period> existing = new ArrayList<>(repository.list(sheet.id()));
        List<Period> made = new ArrayList<>();
        String user = AuditLine.user(http);
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            String name = m.toString();
            LocalDate start = m.atDay(1);
            LocalDate end = m.atEndOfMonth();
            boolean clash = existing.stream().anyMatch(p -> p.name().toLowerCase(Locale.ROOT).equals(name)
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
