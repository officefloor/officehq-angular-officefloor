package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a generate request: real dates yyyy-MM-dd (a blank from-date is the sheet's today). */
public class ValidateGeneratePeriods {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody GeneratePeriodsRequest request, Out<ValidGeneratePeriods> out)
            throws InvalidPeriodException {
        String fromText = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = fromText.isEmpty() ? null : date(fromText, "Enter a from-date as yyyy-mm-dd");
        LocalDate to = date(request == null ? null : request.to(), "Enter a to-date as yyyy-mm-dd");
        if (from != null && to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must not be before the from-date");
        }
        out.set(new ValidGeneratePeriods(from, to));
    }

    private static LocalDate date(String text, String message) throws InvalidPeriodException {
        try {
            return LocalDate.parse(text == null ? "" : text.trim(), ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException(message);
        }
    }
}
