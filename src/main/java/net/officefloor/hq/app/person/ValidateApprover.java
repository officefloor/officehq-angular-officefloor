package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the approver and check it is a single user name (or blank for none), before anything is loaded. */
public class ValidateApprover {

    public void validate(@RequestBody ApproverRequest request, Out<ApproverInput> inputOut)
            throws InvalidPersonException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPersonException("An approver is a single user name.");
        }
        inputOut.set(new ApproverInput(user));
    }
}
