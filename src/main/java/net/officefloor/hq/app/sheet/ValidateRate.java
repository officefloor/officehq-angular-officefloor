package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Collection;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Validates a rate: the grade is one of the sheet's grades, the rate a percent from 0 to 100 with at most two decimals, and the
 * from-date, when given, a real date yyyy-MM-dd (blank: the rate applies from the beginning of time), and the
 * to-date, when given, a real date not before the from-date (blank: no end).
 */
public class ValidateRate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@org.springframework.web.bind.annotation.PathVariable("sheetId") String sheetId, @RequestBody RateRequest request,
            SheetRepository repository, Out<ValidRate> rate) throws InvalidRateException {
        rate.set(check(request, repository.sheetGrades(sheetId)));
    }

    /** The rate form's rules: the validated rate, or refused. */
    static ValidRate check(RateRequest request, Collection<String> grades) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        String text = request == null || request.rate() == null ? "" : request.rate().trim();
        if (!grades.contains(grade)) {
            throw new InvalidRateException("Choose one of the sheet's grades");
        }
        if (text.isEmpty()) {
            throw new InvalidRateException("Enter a rate");
        }
        if (!text.matches("\\d+(\\.\\d{1,2})?")) {
            throw new InvalidRateException("A rate must be a percent from 0.00 to 100.00 with at most two decimals");
        }
        BigDecimal value = new BigDecimal(text).setScale(2);
        if (value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new InvalidRateException("A rate must be a percent from 0.00 to 100.00 with at most two decimals");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a from-date as yyyy-mm-dd");
            }
        }
        String toText = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                to = LocalDate.parse(toText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("Enter a to-date as yyyy-mm-dd");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("A to-date cannot be before the from-date");
            }
        }
        return new ValidRate(grade, value, from, to);
    }
}
