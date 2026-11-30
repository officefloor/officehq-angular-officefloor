package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateHold {
    public void validate(@RequestBody @Valid HoldRequest request, Out<ValidHold> body) throws InvalidPersonException {
        body.set(new ValidHold(request.user().trim(), date(request.from(), "from"), date(request.to(), "to")));
    }

    private static LocalDate date(String value, String which) throws InvalidPersonException {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidPersonException("The hold's " + which + "-date must be a date (yyyy-mm-dd).");
        }
    }
}
