package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the claim's new date from the body; a blank or malformed date is refused. */
public class ValidateRedate {
    public void validate(@RequestBody(required = false) RedateRequest request, Out<ValidRedate> body)
            throws InvalidClaimException {
        String date = request == null || request.date() == null ? "" : request.date().trim();
        if (date.isEmpty()) {
            throw new InvalidClaimException("Re-dating a claim needs its new date.");
        }
        try {
            body.set(new ValidRedate(LocalDate.parse(date)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new date must be a date (yyyy-mm-dd).");
        }
    }
}
