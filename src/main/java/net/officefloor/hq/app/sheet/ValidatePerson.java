package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a person: a name is required (stored trimmed; unique on the sheet ignoring case, checked when stored) the grade is A, B or C, the grade's from-date, when given, is a date, and the terms, when given, a whole number of days 0 to 9999. */
public class ValidatePerson {
    public void validate(@RequestBody PersonRequest request, Out<PersonRequest> person) throws InvalidPersonException {
        person.set(PersonRules.check(request));
    }
}
