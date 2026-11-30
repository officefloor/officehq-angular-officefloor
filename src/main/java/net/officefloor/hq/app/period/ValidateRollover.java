package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.setting.ViewerGuard;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a year end rollover before anything is written: a signed-in steward, a loaded sheet, a year as yyyy,
 * and at least one period on the sheet in that fiscal year (a period whose first day falls in it). Publishes
 * the next fiscal year's months to generate (as the fiscal year generator does) and the rollover itself.
 */
public class ValidateRollover {

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            SettingRepository settings, PeriodRepository repository, Out<ValidGenerate> generate,
            Out<ValidRollover> rollover) throws InvalidPeriodException {
        ViewerGuard.refuse(settings, sheetId, request == null ? null : request.user(), InvalidPeriodException::new);
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String year = request == null || request.year() == null ? "" : request.year().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPeriodException("Sign in first.");
        }
        if (id.isEmpty() || !repository.lockSheet(id)) {
            throw new InvalidPeriodException("Load the sheet first.");
        }
        if (!SettingRepository.STEWARD.equals(settings.roleOf(id, by))) {
            throw new InvalidPeriodException("Only a steward can roll the year over.");
        }
        if (!year.matches("\\d{4}") || Integer.parseInt(year) < 1 || Integer.parseInt(year) > 9998) {
            throw new InvalidPeriodException("Enter a fiscal year as yyyy.");
        }
        YearMonth first = YearMonth.of(Integer.parseInt(year), settings.fiscalStartMonth(id));
        LocalDate from = first.atDay(1);
        LocalDate to = first.plusMonths(11).atEndOfMonth();
        List<Period> old = repository.list(id).stream()
                .filter(p -> !p.from().isBefore(from) && !p.from().isAfter(to))
                .sorted(Comparator.comparing(Period::to).thenComparing(Period::from)).toList();
        if (old.isEmpty()) {
            throw new InvalidPeriodException("FY" + year + " has no periods to roll over.");
        }
        YearMonth next = first.plusMonths(12);
        generate.set(new ValidGenerate(by, id, next, next.plusMonths(11)));
        rollover.set(new ValidRollover(id, by, "FY" + year, old, next.atDay(1), next.plusMonths(11).atEndOfMonth()));
    }
}
