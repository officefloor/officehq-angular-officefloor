package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the crew and refuse a blank name or a missing lead before anything is loaded or written. */
public class ValidateCrew {

    public void validate(@RequestBody CrewRequest request, Out<NewCrew> body) throws InvalidCrewException {
        String name = request == null || request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            throw new InvalidCrewException("Give the crew a name.");
        }
        if (name.length() > 255) {
            throw new InvalidCrewException("A crew name is at most 255 characters.");
        }
        if (request.leadId() == null) {
            throw new InvalidCrewException("Choose the crew's lead.");
        }
        body.set(new NewCrew(name, request.leadId()));
    }
}
