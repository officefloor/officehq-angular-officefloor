package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a person's fields before anything is written. */
public class ValidatePerson {
    public void validate(@RequestBody PersonRequest request, Out<PersonFields> fields)
            throws InvalidSheetRequestException {
        fields.set(PersonRules.check(request));
    }
}
