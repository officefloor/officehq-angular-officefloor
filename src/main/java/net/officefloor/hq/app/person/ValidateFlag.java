package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the flag from the body; refuses a blank reason or an until-date that is not a real yyyy-MM-dd date. */
public class ValidateFlag {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) FlagRequest request, Out<ValidFlag> body)
            throws InvalidPersonException {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidPersonException("A flag needs a reason.");
        }
        String raw = request.until() == null ? "" : request.until().trim();
        LocalDate until = null;
        if (!raw.isEmpty()) {
            try {
                until = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The flag's until-date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidFlag(reason, until));
    }
}
