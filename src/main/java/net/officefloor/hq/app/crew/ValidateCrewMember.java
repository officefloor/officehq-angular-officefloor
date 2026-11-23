package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the member and refuse a missing crew or person before anything is loaded or written. */
public class ValidateCrewMember {

    public void validate(@RequestBody CrewMemberRequest request, Out<NewCrewMember> body) throws InvalidCrewException {
        String crew = request == null || request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty()) {
            throw new InvalidCrewException("Choose the crew.");
        }
        if (request.personId() == null) {
            throw new InvalidCrewException("Choose the person to add to the crew.");
        }
        body.set(new NewCrewMember(crew, request.personId()));
    }
}
