package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a generate request; refuses a from or to that is neither blank nor a date (yyyy-mm-dd). */
public class ValidateGeneratePeriods {
    public void validate(@RequestBody GeneratePeriodsRequest request, Out<ValidGeneratePeriods> body)
            throws InvalidPeriodException {
        LocalDate from = date(request == null ? null : request.from(), "from");
        LocalDate to = date(request == null ? null : request.to(), "to");
        body.set(new ValidGeneratePeriods(from, to));
    }

    private static LocalDate date(String text, String which) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return null;
        try {
            if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", t, 0);
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
