package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the person merged into from the body; refuses one not given as a person id. */
public class ValidateMerge {
    public void validate(@RequestBody(required = false) MergeRequest request, Out<ValidMerge> body)
            throws InvalidPersonException {
        String raw = request == null || request.intoId() == null ? "" : request.intoId().trim();
        try {
            body.set(new ValidMerge(Long.parseLong(raw)));
        } catch (NumberFormatException e) {
            throw new InvalidPersonException("Choose a person on the sheet to merge into.");
        }
    }
}
