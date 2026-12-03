package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate that a patron is chosen before anything is written. */
public class ValidatePatron {
    public void validate(@RequestBody(required = false) PatronRequest request, Out<PatronFields> fields)
            throws InvalidSheetRequestException {
        if (request == null || request.patronId() == null) {
            throw new InvalidSheetRequestException("Choose a patron.");
        }
        fields.set(new PatronFields(request.patronId()));
    }
}
