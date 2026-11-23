package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the date a claim is to be deferred until and check it is a real date before anything is loaded. */
public class ValidateDefer {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody DeferRequest request, Out<Deferral> deferralOut) throws InvalidClaimException {
        String text = request == null || request.until() == null ? "" : request.until().trim();
        if (text.isEmpty()) {
            throw new InvalidClaimException("Give the date the claim is deferred until.");
        }
        try {
            deferralOut.set(new Deferral(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The date must be a real date (yyyy-mm-dd).");
        }
    }
}
