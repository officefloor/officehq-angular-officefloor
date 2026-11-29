package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a watch toggle before anything is written: a loaded sheet, a signed-in user and on or off. */
public class ValidateWatch {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody WatchRequest request,
            PersonRepository repository, Out<ValidWatch> body) throws InvalidPersonException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidPersonException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidPersonException("Load the sheet first.");
        }
        if (request.on() == null) {
            throw new InvalidPersonException("Choose to watch or stop watching.");
        }
        body.set(new ValidWatch(id, by, request.on()));
    }
}
