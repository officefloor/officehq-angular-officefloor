package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the patron from the body; refuses one not given as a person id. */
public class ValidatePatron {
    public void validate(@RequestBody(required = false) PatronRequest request, Out<ValidPatron> body)
            throws InvalidPersonException {
        String raw = request == null || request.patronId() == null ? "" : request.patronId().trim();
        try {
            body.set(new ValidPatron(Long.parseLong(raw)));
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("Choose a person on the sheet as the patron.");
        }
    }
}
