package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimReassign {
    public void validate(@RequestBody @Valid ClaimReassignRequest request, Out<ClaimReassign> body)
            throws InvalidClaimException {
        if (request.personId() == null) {
            throw new InvalidClaimException("Pick the person to move the claim to.");
        }
        body.set(new ClaimReassign(request.user().trim(), request.personId()));
    }
}
