package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a period: a name of at most 200 characters, and real from and to dates yyyy-MM-dd, from not after to. */
public class ValidatePeriod {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody PeriodRequest request, Out<ValidPeriod> period) throws InvalidPeriodException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidPeriodException("Enter a name");
        }
        if (name.length() > 200) {
            throw new InvalidPeriodException("A name must be at most 200 characters");
        }
        LocalDate from = date(request.from(), "Enter a from-date as yyyy-mm-dd");
        LocalDate to = date(request.to(), "Enter a to-date as yyyy-mm-dd");
        if (from.isAfter(to)) {
            throw new InvalidPeriodException("The from-date must not be after the to-date");
        }
        period.set(new ValidPeriod(name, from, to));
    }

    private static LocalDate date(String text, String message) throws InvalidPeriodException {
        try {
            return LocalDate.parse(text == null ? "" : text.trim(), ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPeriodException(message);
        }
    }
}
