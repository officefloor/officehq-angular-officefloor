package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a flag: a non-blank reason, and an until-date that, when given, is a real date yyyy-MM-dd. */
public class ValidateFlag {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody FlagRequest request, Out<ValidFlag> flag) throws InvalidPersonException {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidPersonException("Enter a reason for the flag");
        }
        String text = request.until() == null ? "" : request.until().trim();
        LocalDate until = null;
        if (!text.isEmpty()) {
            try {
                until = LocalDate.parse(text, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("Enter a flag's until-date as yyyy-mm-dd");
            }
        }
        flag.set(new ValidFlag(reason, until));
    }
}
