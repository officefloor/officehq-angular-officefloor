package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.settings.Viewers;
import net.officefloor.hq.app.settings.ViewerRefusedException;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRate {
    private static final Pattern PERCENT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");
    private static final BigDecimal MAX = new BigDecimal("99999.99");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@PathVariable("sheetId") String sheetId, SettingsRepository viewerSettings, net.officefloor.hq.app.grade.GradeRepository grades, @PathVariable("grade") String grade, @RequestBody @Valid RateRequest request,
            Out<ValidRate> body) throws InvalidRateException, ViewerRefusedException {
        Viewers.refuse(viewerSettings, sheetId, request.user());
        body.set(check(grades.grades(sheetId), request.user().trim(), grade, request.rate(), request.from(), request.to()));
    }

    /** Checks one rate with the rate form's rules; the rate as it would be set. */
    static ValidRate check(java.util.Collection<String> grades, String user, String grade, String rateText, String fromInput, String toInput) throws InvalidRateException {
        String g = grade == null ? "" : grade.trim();
        if (!grades.contains(g)) {
            throw new InvalidRateException("The grade must be one of the sheet's grades.");
        }
        String rate = rateText == null ? "" : rateText.trim();
        if (rate.isEmpty()) {
            throw new InvalidRateException("A rate needs a percent.");
        }
        if (!PERCENT.matcher(rate).matches() || new BigDecimal(rate).compareTo(MAX) > 0) {
            throw new InvalidRateException("The rate must be a percent from 0.00 to 99999.99 with up to two decimals.");
        }
        String fromText = fromInput == null ? "" : fromInput.trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a date (yyyy-mm-dd), or blank for from the start.");
            }
        }
        String toText = toInput == null ? "" : toInput.trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                to = LocalDate.parse(toText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be a date (yyyy-mm-dd), or blank for no end.");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date.");
            }
        }
        return new ValidRate(user, g, new BigDecimal(rate).setScale(2), from, to);
    }
}
