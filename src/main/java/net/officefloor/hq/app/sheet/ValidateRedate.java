package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a re-dating: its new date is a real date yyyy-MM-dd. */
public class ValidateRedate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RedateRequest request, Out<ValidRedate> redate) throws InvalidClaimStatusException {
        redate.set(new ValidRedate(parse(request == null ? null : request.date())));
    }

    /** The new date of a re-dating, refused unless it is a real date yyyy-MM-dd. */
    static LocalDate parse(String date) throws InvalidClaimStatusException {
        String text = date == null ? "" : date.trim();
        if (text.isEmpty()) {
            throw new InvalidClaimStatusException("Enter the claim's new date", false);
        }
        try {
            return LocalDate.parse(text, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimStatusException("Enter the claim's new date as yyyy-mm-dd", false);
        }
    }
}
