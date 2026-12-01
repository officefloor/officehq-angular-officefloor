package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

public class GeneratePeriods {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void generate(@PathVariable("sheetId") String sheetId, @Val ValidPeriodGenerate request,
            SheetRepository sheets, PeriodRepository periods, SettingsRepository settings, Audit audit,
            Out<PeriodsGenerated> result) throws SheetNotFoundException, InvalidPeriodException {
        String id = sheetId.trim();
        LocalDate today = sheets.today(id).orElseThrow(() -> new SheetNotFoundException(id));
        if (request.quarterYear() != null) {
            quarters(id, request, today, periods, audit, result);
            return;
        }
        LocalDate from;
        LocalDate to;
        if (request.fiscalYear() != null) {
            // The fiscal year FY<yyyy> starts on the first day of the fiscal start month in yyyy.
            if (!request.fiscalYear().matches("\\d{4}")) {
                throw new InvalidPeriodException("The fiscal year must be a year (yyyy).");
            }
            LocalDate[] fy = fiscalYear(id, Integer.parseInt(request.fiscalYear()), settings);
            from = fy[0];
            to = fy[1];
        } else {
            from = date(request.from(), "from", today);
            to = date(request.to(), "to", today);
        }
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        }
        periods.lockSheet(id);
        int made = months(id, request.user(), from, to, periods, audit);
        result.set(new PeriodsGenerated(made, periods.list(id)));
    }

    /** The first and last days of the fiscal year FY<year>: its twelve months from the sheet's fiscal start month in that year. */
    static LocalDate[] fiscalYear(String id, int year, SettingsRepository settings) {
        YearMonth first = YearMonth.of(year, settings.fiscalStartMonth(id));
        return new LocalDate[] { first.atDay(1), first.plusMonths(11).atEndOfMonth() };
    }

    /**
     * One period per calendar month from the from-date's month to the to-date's month, named yyyy-mm, each audited
     * as PERIOD_ADDED; a month already named or overlapping a period is left out. Answers how many were made.
     */
    static int months(String id, String user, LocalDate from, LocalDate to, PeriodRepository periods, Audit audit) {
        int made = 0;
        YearMonth last = YearMonth.from(to);
        for (YearMonth m = YearMonth.from(from); !m.isAfter(last); m = m.plusMonths(1)) {
            String name = String.format("%04d-%02d", m.getYear(), m.getMonthValue());
            LocalDate start = m.atDay(1);
            LocalDate end = m.atEndOfMonth();
            if (periods.nameTaken(id, name) || periods.overlapping(id, start, end) != null) {
                continue;
            }
            PeriodResponse added = periods.add(id, name, start, end);
            audit.change("PERIOD_ADDED", id, user, "period=" + added.name(), "from=" + added.from(),
                    "to=" + added.to());
            made++;
        }
        return made;
    }

    /** The four calendar quarters of a year, named yyyy-Q1 to yyyy-Q4, each added as the period form would add it. */
    private static void quarters(String id, ValidPeriodGenerate request, LocalDate today, PeriodRepository periods,
            Audit audit, Out<PeriodsGenerated> result) throws InvalidPeriodException {
        String text = request.quarterYear();
        int year;
        if (text.isEmpty()) {
            year = today.getYear();
        } else if (text.matches("\\d{4}")) {
            year = Integer.parseInt(text);
        } else {
            throw new InvalidPeriodException("The year must be a year (yyyy).");
        }
        periods.lockSheet(id);
        int made = 0;
        for (int q = 1; q <= 4; q++) {
            YearMonth first = YearMonth.of(year, q * 3 - 2);
            String name = String.format("%04d-Q%d", year, q);
            LocalDate start = first.atDay(1);
            LocalDate end = first.plusMonths(2).atEndOfMonth();
            if (periods.nameTaken(id, name) || periods.overlapping(id, start, end) != null) {
                continue;
            }
            PeriodResponse added = periods.add(id, name, start, end);
            audit.change("PERIOD_ADDED", id, request.user(), "period=" + added.name(), "from=" + added.from(),
                    "to=" + added.to());
            made++;
        }
        result.set(new PeriodsGenerated(made, periods.list(id)));
    }

    private static LocalDate date(String text, String which, LocalDate today) throws InvalidPeriodException {
        if (text == null || text.isBlank()) {
            return today;
        }
        try {
            return LocalDate.parse(text.trim(), ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
