package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the delegation and check the user is named before anything is loaded or written. */
public class ValidateDelegation {

    public void validate(@RequestBody DelegationRequest request, Out<DelegationInput> body)
            throws InvalidSettingException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidSettingException("Give the user name the steward role is delegated to.");
        }
        body.set(new DelegationInput(user, request.from() == null ? "" : request.from().trim(),
                request.to() == null ? "" : request.to().trim()));
    }
}
