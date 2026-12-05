package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the date to defer the claim until from the body; a blank or malformed date is refused. */
public class ValidateDefer {
    public void validate(@RequestBody(required = false) DeferRequest request, Out<ValidDefer> body)
            throws InvalidClaimException {
        String until = request == null || request.until() == null ? "" : request.until().trim();
        if (until.isEmpty()) {
            throw new InvalidClaimException("A deferral needs a date.");
        }
        try {
            body.set(new ValidDefer(LocalDate.parse(until)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The deferral date must be a date (yyyy-mm-dd).");
        }
    }
}
