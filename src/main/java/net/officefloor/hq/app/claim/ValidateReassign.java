package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the move of a claim and check it names a person before anything is loaded. */
public class ValidateReassign {

    public void validate(@RequestBody ReassignRequest request, Out<ReassignTarget> targetOut)
            throws InvalidClaimException {
        String to = request == null || request.toPersonId() == null ? "" : request.toPersonId().trim();
        try {
            targetOut.set(new ReassignTarget(Long.parseLong(to)));
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose the person the claim moves to.");
        }
    }
}
