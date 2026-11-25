package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a reassign: it names the person to move the claim to. */
public class ValidateReassign {
    public void validate(@RequestBody ReassignRequest request, Out<ValidReassign> reassign)
            throws InvalidClaimStatusException {
        if (request == null || request.personId() == null) {
            throw new InvalidClaimStatusException("Choose the person to move the claim to", false);
        }
        reassign.set(new ValidReassign(request.personId()));
    }
}
