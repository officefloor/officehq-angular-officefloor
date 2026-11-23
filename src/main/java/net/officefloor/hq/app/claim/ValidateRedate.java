package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the new date of a claim being re-dated and check it is a real date before anything is loaded. */
public class ValidateRedate {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody RedateRequest request, Out<Redating> redatingOut) throws InvalidClaimException {
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Give the new date of the claim.");
        }
        try {
            redatingOut.set(new Redating(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The date must be a real date (yyyy-mm-dd).");
        }
    }
}
