package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and check a rollover of fiscal year FY<yyyy>, by a steward only: the year must be a year and have at least one
 * period on the sheet within its dates. Publishes the generate of the next fiscal year and the rollover itself.
 */
public class ValidateRollover {
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody RolloverRequest request,
            SettingsRepository settings, SheetRepository sheets, PeriodRepository periods, Out<PeriodGenerate> generate,
            Out<Rollover> rollover) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        String user = request.user().trim();
        if (settings.isArchived(id)) {
            throw new InvalidPeriodException(SettingsRepository.ARCHIVED_REFUSED);
        }
        if (settings.roleOf(id, user) != Role.STEWARD) {
            throw new InvalidPeriodException("Only a steward can roll the year over");
        }
        String year = request.year() == null ? "" : request.year().trim();
        if (!YEAR.matcher(year).matches() || Integer.parseInt(year) < 1 || Integer.parseInt(year) > 9998) {
            throw new InvalidPeriodException("The fiscal year must be a year (yyyy)");
        }
        LocalDate oldFrom = LocalDate.of(Integer.parseInt(year), settings.fiscalStartMonth(id), 1);
        LocalDate oldTo = oldFrom.plusMonths(12).minusDays(1);
        boolean any = periods.list(id).stream()
                .anyMatch(p -> !p.from().isBefore(oldFrom) && !p.to().isAfter(oldTo));
        if (!any) {
            throw new InvalidPeriodException("FY" + year + " has no periods to roll over");
        }
        LocalDate newFrom = oldFrom.plusMonths(12);
        LocalDate newTo = newFrom.plusMonths(12).minusDays(1);
        generate.set(new PeriodGenerate(id, user, newFrom, newTo));
        rollover.set(new Rollover(id, user, year, oldFrom, oldTo, newFrom, newTo));
    }
}
