package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a new hold: its from- and to-dates, when given, are real dates yyyy-MM-dd. */
public class ValidateHold {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody HoldRequest request, Out<ValidHold> hold) throws InvalidPersonException {
        LocalDate from = parse(request == null ? null : request.from(), "Enter a hold's from-date as yyyy-mm-dd");
        LocalDate to = parse(request == null ? null : request.to(), "Enter a hold's to-date as yyyy-mm-dd");
        hold.set(new ValidHold(from, to));
    }

    private static LocalDate parse(String value, String message) throws InvalidPersonException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException(message);
        }
    }
}
