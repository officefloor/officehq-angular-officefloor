package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a crew before anything is written: name trimmed, not blank, and a lead (a repeat is refused on save). */
public class ValidateCrew {
    public void validate(@RequestBody CrewRequest request, Out<CrewRequest> crew) throws InvalidSheetRequestException {
        String t = request == null || request.name() == null ? "" : request.name().trim();
        if (t.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a crew name.");
        }
        if (t.length() > 200) {
            throw new InvalidSheetRequestException("A crew name is at most 200 characters.");
        }
        if (request.leadId() == null) {
            throw new InvalidSheetRequestException("Choose a lead.");
        }
        crew.set(new CrewRequest(t, request.leadId()));
    }
}
