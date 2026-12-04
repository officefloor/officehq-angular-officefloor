package net.officefloor.hq.app.crew;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a crew member before anything is written: a crew and a person. */
public class ValidateCrewMember {
    public void validate(@RequestBody CrewMemberRequest request, Out<CrewMemberRequest> member)
            throws InvalidSheetRequestException {
        String crew = request == null || request.crew() == null ? "" : request.crew().trim();
        if (crew.isEmpty()) {
            throw new InvalidSheetRequestException("Choose a crew.");
        }
        if (request.personId() == null) {
            throw new InvalidSheetRequestException("Choose a person.");
        }
        member.set(new CrewMemberRequest(crew, request.personId()));
    }
}
