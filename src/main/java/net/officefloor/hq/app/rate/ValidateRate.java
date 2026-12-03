package net.officefloor.hq.app.rate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Set;
import java.util.regex.Pattern;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a rate before anything is written. */
public class ValidateRate {
    private static final Set<String> GRADES = Set.of("A", "B", "C");
    private static final Pattern RATE = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");
    private static final BigDecimal MAX = new BigDecimal("100");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RateRequest request, Out<RateFields> fields)
            throws InvalidSheetRequestException {
        String grade = request == null || request.grade() == null ? "" : request.grade().trim().toUpperCase();
        if (!GRADES.contains(grade)) {
            throw new InvalidSheetRequestException("Choose a grade of A, B or C.");
        }
        String rate = request.rate() == null ? "" : request.rate().trim();
        if (rate.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a rate.");
        }
        if (!RATE.matcher(rate).matches() || new BigDecimal(rate).compareTo(MAX) > 0) {
            throw new InvalidSheetRequestException("Enter a rate from 0.00 to 100.00 with up to two decimals.");
        }
        String rawFrom = request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!rawFrom.isEmpty()) {
            try {
                from = LocalDate.parse(rawFrom, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a from-date as yyyy-mm-dd.");
            }
        }
        String rawTo = request.to() == null ? "" : request.to().trim();
        LocalDate to = null;
        if (!rawTo.isEmpty()) {
            try {
                to = LocalDate.parse(rawTo, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a to-date as yyyy-mm-dd.");
            }
            if (from != null && to.isBefore(from)) {
                throw new InvalidSheetRequestException("The to-date cannot be before the from-date.");
            }
        }
        fields.set(new RateFields(grade, new BigDecimal(rate).setScale(2), from, to));
    }
}
