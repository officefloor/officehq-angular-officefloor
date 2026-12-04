package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the retirement from the body; refuses a from-date that is not a real yyyy-MM-dd date (blank = today). */
public class ValidateRetirement {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) RetireRequest request, Out<ValidRetirement> body)
            throws InvalidPersonException {
        String raw = request == null || request.from() == null ? "" : request.from().trim();
        LocalDate from = null;
        if (!raw.isEmpty()) {
            try {
                from = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidRetirement(from));
    }
}
