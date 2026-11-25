package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the delegation's body (read once here) and requires a user name; the dates are checked against the sheet. */
public class ValidateDelegation {
    public void validate(@RequestBody DelegationRequest request, Out<DelegationRequest> body)
            throws InvalidDelegationException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidDelegationException("Enter a user name");
        }
        body.set(new DelegationRequest(user, request.from(), request.to()));
    }
}
