package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a hold or release before anything is written: a loaded sheet and a signed-in user. */
public class ValidateHold {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody HoldRequest request,
            PersonRepository repository, Out<ValidHold> body) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        body.set(new ValidHold(id, by));
    }
}
