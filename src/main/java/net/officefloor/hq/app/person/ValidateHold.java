package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the hold and check its dates are real dates (or blank) and in order, before anything is loaded. */
public class ValidateHold {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody HoldRequest request, Out<HoldInput> inputOut) throws InvalidPersonException {
        LocalDate from = parse(request == null ? null : request.from(), "from");
        LocalDate to = parse(request == null ? null : request.to(), "to");
        if (from != null && to != null && to.isBefore(from)) {
            throw new InvalidPersonException("The hold's to-date must not be before its from-date.");
        }
        inputOut.set(new HoldInput(from, to));
    }

    private static LocalDate parse(String value, String which) throws InvalidPersonException {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("The hold's " + which + "-date must be a real date (yyyy-mm-dd).");
        }
    }
}
