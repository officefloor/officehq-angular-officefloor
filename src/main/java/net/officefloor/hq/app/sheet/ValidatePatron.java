package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates naming a patron: it must say who the patron is. */
public class ValidatePatron {
    public void validate(@RequestBody PatronRequest request, Out<ValidPatron> patron) throws InvalidPersonException {
        if (request == null || request.patronId() == null || request.patronId() < 0) {
            throw new InvalidPersonException("Choose a person to name as patron");
        }
        patron.set(new ValidPatron(request.patronId()));
    }
}
