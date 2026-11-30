package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Checks a set of a rate before anything is written: a signed-in user, a loaded sheet, a grade of
 * A, B or C, a percent of 0.00 or more with at most two decimals and a from-date as yyyy-mm-dd
 * (blank for the beginning of time) and a to-date as yyyy-mm-dd on or after it (blank for no end). Publishes the checked rate.
 */
public class ValidateRate {

    private static final Pattern PCT = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @PathVariable("grade") String grade,
            @RequestBody RateRequest request, net.officefloor.hq.app.setting.SettingRepository viewerRoles, RateRepository repository, Out<ValidRate> rate)
            throws InvalidRateException {
        net.officefloor.hq.app.setting.ViewerGuard.refuse(viewerRoles, sheetId, request == null ? null : request.user(), InvalidRateException::new);
        rate.set(check(sheetId, grade, request, repository));
    }

    /** The rate form's rules for one set of a rate (all but the viewer guard): the checked rate, or the refusal. */
    static ValidRate check(String sheetId, String grade, RateRequest request, RateRepository repository)
            throws InvalidRateException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String g = grade == null ? "" : grade.trim();
        String pct = request == null || request.pct() == null ? "" : request.pct().trim();
        String from = request == null || request.from() == null ? "" : request.from().trim();
        String until = request == null || request.to() == null ? "" : request.to().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidRateException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidRateException("Load the sheet first.");
        }
        if (g.isEmpty() || !net.officefloor.hq.app.grade.GradeRepository.exists(repository.jdbc(), id, g)) {
            throw new InvalidRateException("Choose one of the sheet's grades.");
        }
        if (pct.isEmpty()) {
            throw new InvalidRateException("Enter a rate.");
        }
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException("Enter a rate of 0.00 or more, with at most two decimals.");
        }
        LocalDate day = null;
        if (!from.isEmpty()) {
            if (!from.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd.");
            }
            try {
                day = LocalDate.parse(from);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        LocalDate to = null;
        if (!until.isEmpty()) {
            if (!until.matches("\\d{4}-\\d{2}-\\d{2}")) {
                throw new InvalidRateException("Enter a to-date as yyyy-mm-dd.");
            }
            try {
                to = LocalDate.parse(until);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a to-date as yyyy-mm-dd.");
            }
            if (day != null && to.isBefore(day)) {
                throw new InvalidRateException("Enter a to-date on or after the from-date.");
            }
        }
        return new ValidRate(by, id, g, new BigDecimal(pct).setScale(2, RoundingMode.UNNECESSARY), day, to);
    }
}
