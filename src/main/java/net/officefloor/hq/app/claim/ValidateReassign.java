package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the person a claim moves to from the body; a missing person is refused. */
public class ValidateReassign {
    public void validate(@RequestBody(required = false) ReassignRequest request, Out<ReassignRequest> body)
            throws InvalidClaimException {
        String personId = request == null || request.personId() == null ? "" : request.personId().trim();
        if (personId.isEmpty()) {
            throw new InvalidClaimException("Choose the person to move the claim to.");
        }
        body.set(new ReassignRequest(personId));
    }
}
