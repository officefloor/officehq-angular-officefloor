package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the claim's new due-by from the body; a blank or malformed date is refused. */
public class ValidateDueBy {
    public void validate(@RequestBody(required = false) DueByRequest request, Out<ValidDueBy> body)
            throws InvalidClaimException {
        String date = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
        if (date.isEmpty()) {
            throw new InvalidClaimException("Setting a claim's due-by needs the new due-by.");
        }
        try {
            body.set(new ValidDueBy(LocalDate.parse(date)));
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The new due-by must be a date (yyyy-mm-dd).");
        }
    }
}
