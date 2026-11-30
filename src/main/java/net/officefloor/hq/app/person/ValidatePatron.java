package net.officefloor.hq.app.person;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidatePatron {
    public void validate(@RequestBody @Valid PatronRequest request, Out<PatronRequest> body)
            throws InvalidPersonException {
        if (request.patronId() == null) {
            throw new InvalidPersonException("Pick a person to name as patron.");
        }
        body.set(new PatronRequest(request.user().trim(), request.patronId()));
    }
}
