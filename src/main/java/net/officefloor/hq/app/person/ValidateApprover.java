package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the approver from the body; refuses a user name with spaces inside or longer than 200 characters. */
public class ValidateApprover {
    public void validate(@RequestBody(required = false) ApproverRequest request, Out<ValidApprover> body)
            throws InvalidPersonException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.length() > 200 || user.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidPersonException("An approver must be a single user name.");
        }
        body.set(new ValidApprover(user));
    }
}
