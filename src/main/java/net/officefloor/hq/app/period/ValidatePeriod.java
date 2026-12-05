package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the period; refuses a blank name, a from or to that is not a date (yyyy-mm-dd), a to before the from, or a cap
 * that is not a whole number of 1 or more (blank: none). */
public class ValidatePeriod {
    public void validate(@RequestBody PeriodRequest request, Out<ValidPeriod> body) throws InvalidPeriodException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPeriodException("The period needs a name.");
        }
        if (name.length() > 200) {
            throw new InvalidPeriodException("The period's name must be 200 characters or fewer.");
        }
        LocalDate from = date(request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (to.isBefore(from)) {
            throw new InvalidPeriodException("The period's to-date must be on or after its from-date.");
        }
        body.set(new ValidPeriod(name, from, to, cap(request.cap())));
    }

    private static Integer cap(String text) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return null;
        if (!t.matches("\\d{1,9}") || Integer.parseInt(t) < 1) {
            throw new InvalidPeriodException("The period's cap must be a whole number of 1 or more, or blank for none.");
        }
        return Integer.parseInt(t);
    }

    private static LocalDate date(String text, String which) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        try {
            if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", t, 0);
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The period's " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
