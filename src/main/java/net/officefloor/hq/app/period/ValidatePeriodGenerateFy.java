package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Bind and validate a generate of a fiscal year's twelve monthly periods: fiscal year FY<yyyy> starts on the first of the
 * sheet's fiscal start month in calendar year yyyy and runs twelve months; published as a generate over those months.
 */
public class ValidatePeriodGenerateFy {
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodGenerateFyRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<PeriodGenerate> out) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        Sheet sheet = id.isEmpty() ? null : sheets.find(id).orElse(null);
        if (sheet == null) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        if (settings.isViewer(id, request.user())) {
            throw new InvalidPeriodException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(id)) {
            throw new InvalidPeriodException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String year = request.year() == null ? "" : request.year().trim();
        if (!YEAR.matcher(year).matches() || Integer.parseInt(year) < 1) {
            throw new InvalidPeriodException("The fiscal year must be a year (yyyy)");
        }
        LocalDate from = LocalDate.of(Integer.parseInt(year), settings.fiscalStartMonth(id), 1);
        LocalDate to = from.plusMonths(12).minusDays(1);
        out.set(new PeriodGenerate(id, request.user().trim(), from, to));
    }
}
