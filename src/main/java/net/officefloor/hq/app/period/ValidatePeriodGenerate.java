package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a generate of monthly periods for a sheet that exists (from on or before to; blank dates are the sheet's today). */
public class ValidatePeriodGenerate {
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodGenerateRequest request,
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
        LocalDate from = date(request.from(), "from", sheet.today());
        LocalDate to = date(request.to(), "to", sheet.today());
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must not be before the from-date");
        }
        out.set(new PeriodGenerate(id, request.user().trim(), from, to));
    }

    private static LocalDate date(String raw, String which, LocalDate today) throws InvalidPeriodException {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            return today;
        }
        if (!DATE.matcher(v).matches()) {
            throw new InvalidPeriodException("The " + which + "-date must be yyyy-mm-dd");
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + which + "-date must be yyyy-mm-dd");
        }
    }
}
