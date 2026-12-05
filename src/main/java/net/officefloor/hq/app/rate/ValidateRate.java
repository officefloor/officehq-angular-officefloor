package net.officefloor.hq.app.rate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the rate; refuses a to-date before the from-date, a from- or to-date that is not a date (yyyy-mm-dd), or a grade other than A, B or C, or a percent that is not 0 or more with up to two decimals. */
public class ValidateRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern PCT = Pattern.compile("\\d{1,7}(\\.\\d{1,2})?");

    public void validate(@PathVariable("grade") String grade, @RequestBody RateRequest request,
            Out<ValidRate> body) throws InvalidRateException {
        String g = grade == null ? "" : grade.trim();
        String pct = request == null || request.pct() == null ? "" : request.pct().trim();
        if (!GRADES.contains(g)) {
            throw new InvalidRateException("The grade must be A, B or C.");
        }
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException(
                    "The rate must be a percent of 0.00 or more, with up to two decimals.");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                if (!fromText.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", fromText, 0);
                from = LocalDate.parse(fromText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a date (yyyy-mm-dd), or blank.");
            }
        }
        String toText = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                if (!toText.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", toText, 0);
                to = LocalDate.parse(toText);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be a date (yyyy-mm-dd), or blank.");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date.");
            }
        }
        String[] parts = pct.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        body.set(new ValidRate(g, Long.parseLong(parts[0]) * 100 + Long.parseLong(frac), from, to));
    }
}
