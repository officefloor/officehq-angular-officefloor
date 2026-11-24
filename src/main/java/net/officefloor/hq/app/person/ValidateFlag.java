package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the flag and check it has a reason and a real until-date, before anything is loaded. */
public class ValidateFlag {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody FlagRequest request, Out<FlagInput> inputOut) throws InvalidPersonException {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidPersonException("Give the reason the person is flagged.");
        }
        if (reason.chars().anyMatch(Character::isWhitespace)) {
            reason = reason.replaceAll("\\s+", " ");
        }
        String text = request.until() == null ? "" : request.until().trim();
        LocalDate until;
        try {
            until = LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("The flag's until-date must be a real date (yyyy-mm-dd).");
        }
        inputOut.set(new FlagInput(reason, until));
    }
}
