package net.officefloor.hq.app.crew;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a crew member; refuses a missing crew or person. */
public class ValidateCrewMember {
    public void validate(@RequestBody(required = false) CrewMemberRequest request, Out<ValidCrewMember> body)
            throws InvalidCrewException {
        String crew = request == null || request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty()) throw new InvalidCrewException("Choose a crew.");
        long person;
        try {
            person = Long.parseLong(request.personId() == null ? "" : request.personId().trim());
        } catch (NumberFormatException e) {
            throw new InvalidCrewException("Choose a person.");
        }
        body.set(new ValidCrewMember(crew, person));
    }
}
