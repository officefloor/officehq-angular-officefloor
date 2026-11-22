package net.officefloor.hq.app.period;

import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a generate of a calendar year's four quarterly periods (the year as yyyy). */
public class ValidatePeriodGenerateQuarters {
    private static final Pattern YEAR = Pattern.compile("^\\d{4}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodGenerateQuartersRequest request,
            SettingsRepository settings, SheetRepository sheets, Out<PeriodGenerateQuarters> out) throws InvalidPeriodException {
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
            throw new InvalidPeriodException("The year must be a year (yyyy)");
        }
        out.set(new PeriodGenerateQuarters(id, request.user().trim(), Integer.parseInt(year)));
    }
}
