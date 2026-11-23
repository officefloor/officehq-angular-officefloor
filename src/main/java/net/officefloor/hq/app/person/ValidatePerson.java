package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the person's values and check them before anything is loaded or written. */
public class ValidatePerson {

    public void validate(@RequestBody PersonRequest request, Out<PersonRequest> body) throws InvalidPersonException {
        body.set(PersonChecks.check(request));
    }
}
