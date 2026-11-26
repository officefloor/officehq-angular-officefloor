package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a crew: a name trimmed, not blank, at most 200 characters, and a lead chosen. */
public class ValidateCrew {
    public void validate(@RequestBody CrewRequest request, Out<ValidCrew> crew) throws InvalidCrewException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidCrewException("Enter a crew name");
        }
        if (name.length() > 200) {
            throw new InvalidCrewException("A crew name is at most 200 characters");
        }
        if (request.leadId() == null) {
            throw new InvalidCrewException("Choose a lead");
        }
        crew.set(new ValidCrew(name, request.leadId()));
    }
}
