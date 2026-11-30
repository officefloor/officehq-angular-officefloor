package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateRetire {
    public void validate(@RequestBody @Valid RetireRequest request, Out<ValidRetire> body)
            throws InvalidPersonException {
        LocalDate date = null;
        if (request.date() != null && !request.date().trim().isEmpty()) {
            try {
                date = LocalDate.parse(request.date().trim());
            } catch (DateTimeParseException e) {
                throw new InvalidPersonException("The retirement date must be a date (yyyy-mm-dd).");
            }
        }
        body.set(new ValidRetire(request.user().trim(), date));
    }
}
