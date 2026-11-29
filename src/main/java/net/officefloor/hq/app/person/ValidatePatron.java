package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a patron to name before anything is written: a loaded sheet, a signed-in user and a patron chosen. */
public class ValidatePatron {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody PatronRequest request,
            PersonRepository repository, Out<ValidPatron> body) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (request.patronId() == null) {
            throw new InvalidPersonException("Choose a patron.");
        }
        body.set(new ValidPatron(id, by, request.patronId()));
    }
}
