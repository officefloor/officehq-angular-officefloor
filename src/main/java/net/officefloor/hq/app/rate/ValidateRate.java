package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a grade's rate on a sheet that exists. */
public class ValidateRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    /** A percent 0.00 or more with at most two decimals (and at most 5 whole digits, as stored). */
    private static final Pattern DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Pattern PCT = Pattern.compile("^(\\d{1,5}(\\.\\d{0,2})?|\\.\\d{1,2})$");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateRequest request, SettingsRepository settings, SheetRepository sheets, Out<RateChange> out)
            throws InvalidRateException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidRateException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidRateException("Sign in first");
        }
        if (settings.isViewer(sheetId, request.user())) {
            throw new InvalidRateException(SettingsRepository.VIEWER_REFUSED);
        }
        if (settings.isArchived(sheetId)) {
            throw new InvalidRateException(SettingsRepository.ARCHIVED_REFUSED);
        }
        String g = grade == null ? "" : grade.trim();
        if (!GRADES.contains(g)) {
            throw new InvalidRateException("The grade must be A, B or C");
        }
        String rate = request.rate() == null ? "" : request.rate().trim();
        if (rate.isEmpty()) {
            throw new InvalidRateException("A rate is required");
        }
        if (!PCT.matcher(rate).matches()) {
            throw new InvalidRateException("The rate must be a percent, 0.00 or more, with at most two decimals");
        }
        LocalDate from = null;
        String rawFrom = request.from() == null ? "" : request.from().trim();
        if (!rawFrom.isEmpty()) {
            if (!DATE.matcher(rawFrom).matches()) {
                throw new InvalidRateException("The from-date must be yyyy-mm-dd");
            }
            try {
                from = LocalDate.parse(rawFrom);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be yyyy-mm-dd");
            }
        }
        LocalDate to = null;
        String rawTo = request.to() == null ? "" : request.to().trim();
        if (!rawTo.isEmpty()) {
            if (!DATE.matcher(rawTo).matches()) {
                throw new InvalidRateException("The to-date must be yyyy-mm-dd");
            }
            try {
                to = LocalDate.parse(rawTo);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be yyyy-mm-dd");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date");
            }
        }
        out.set(new RateChange(id, request.user().trim(), g, new BigDecimal(rate).setScale(2), from, to));
    }
}
