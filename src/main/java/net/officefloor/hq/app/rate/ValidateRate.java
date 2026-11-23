package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the rate and check it before anything is loaded or written. */
public class ValidateRate {

    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final Pattern PCT = Pattern.compile("\\d{1,5}(\\.\\d{1,2})?");

    public void validate(@RequestBody RateRequest request, Out<RateInput> body) throws InvalidRateException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim();
        if (!GRADES.contains(grade)) {
            throw new InvalidRateException("The grade must be A, B or C.");
        }
        String pct = request.pct() == null ? "" : request.pct().trim();
        if (!PCT.matcher(pct).matches()) {
            throw new InvalidRateException("The rate must be a percent of 0.00 or more, with up to two decimals.");
        }
        String fromText = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!fromText.isEmpty()) {
            try {
                from = LocalDate.parse(fromText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The from-date must be a real date (yyyy-mm-dd).");
            }
        }
        String toText = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!toText.isEmpty()) {
            try {
                to = LocalDate.parse(toText, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidRateException("The to-date must be a real date (yyyy-mm-dd).");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidRateException("The to-date must not be before the from-date.");
            }
        }
        body.set(new RateInput(grade, new BigDecimal(pct).setScale(2), from, to));
    }
}
