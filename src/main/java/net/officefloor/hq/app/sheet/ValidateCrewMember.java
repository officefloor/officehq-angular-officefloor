package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a crew member: a crew name and a person chosen. */
public class ValidateCrewMember {
    public void validate(@RequestBody CrewMemberRequest request, Out<ValidCrewMember> member)
            throws InvalidCrewException {
        String crew = request == null || request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty()) {
            throw new InvalidCrewException("Choose a crew");
        }
        if (request.personId() == null) {
            throw new InvalidCrewException("Choose a person");
        }
        member.set(new ValidCrewMember(crew, request.personId()));
    }
}
