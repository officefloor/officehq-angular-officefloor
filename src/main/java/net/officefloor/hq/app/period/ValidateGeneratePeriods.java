package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the dates to generate periods between and check them on their own before anything is loaded
 *  or written: each blank or a real date, and the to-date not before the from-date. */
public class ValidateGeneratePeriods {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody GeneratePeriodsRequest request, Out<GeneratePeriodsInput> body)
            throws InvalidPeriodException {
        LocalDate from = date(request == null ? null : request.from(), "from-date");
        LocalDate to = date(request == null ? null : request.to(), "to-date");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPeriodException("The to-date must be on or after the from-date.");
        }
        body.set(new GeneratePeriodsInput(from, to));
    }

    private static LocalDate date(String text, String what) throws InvalidPeriodException {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException("The " + what + " must be a real date (yyyy-mm-dd).");
        }
    }
}
