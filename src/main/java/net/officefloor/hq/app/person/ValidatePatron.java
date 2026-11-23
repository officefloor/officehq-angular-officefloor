package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the patron and check one is chosen, before anything is loaded. */
public class ValidatePatron {

    public void validate(@RequestBody PatronRequest request, Out<PatronInput> inputOut) throws InvalidPersonException {
        if (request == null || request.patronId() == null) {
            throw new InvalidPersonException("Choose a person to name as patron.");
        }
        inputOut.set(new PatronInput(request.patronId()));
    }
}
