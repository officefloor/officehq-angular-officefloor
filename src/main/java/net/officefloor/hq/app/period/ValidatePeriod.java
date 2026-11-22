package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a period for a sheet that exists (a name, from on or before to). */
public class ValidatePeriod {
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern CAP = Pattern.compile("^\\d{1,9}$");
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9 _.-]{1,100}$");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PeriodRequest request, SettingsRepository settings,
            SheetRepository sheets, Out<PeriodChange> out) throws InvalidPeriodException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidPeriodException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidPeriodException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidPeriodException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidPeriodException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPeriodException("A name is required");
        }
        if (!NAME.matcher(name).matches()) {
            throw new InvalidPeriodException("The name may use letters, digits, spaces, '-', '_' and '.', up to 100");
        }
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (from.isAfter(to)) {
            throw new InvalidPeriodException("The from-date must be on or before the to-date");
        }
        Integer cap = null;
        String rawCap = request.cap() == null ? "" : request.cap().trim();
        if (!rawCap.isEmpty()) {
            if (!CAP.matcher(rawCap).matches()) {
                throw new InvalidPeriodException("The cap must be a whole number of 1 or more, or blank");
            }
            try {
                cap = Integer.valueOf(rawCap);
            } catch (NumberFormatException e) {
                throw new InvalidPeriodException("The cap must be a whole number of 1 or more, or blank");
            }
            if (cap < 1) {
                throw new InvalidPeriodException("The cap must be a whole number of 1 or more, or blank");
            }
        }
        out.set(new PeriodChange(id, request.user().trim(), name, from, to, cap));
    }

    private static LocalDate date(String raw, String which) throws InvalidPeriodException {
        String v = raw == null ? "" : raw.trim();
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
