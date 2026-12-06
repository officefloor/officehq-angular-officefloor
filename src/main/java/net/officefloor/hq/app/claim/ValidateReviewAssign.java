package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the user to assign a claim's review to from the body; a blank user is refused. */
public class ValidateReviewAssign {
    public void validate(@RequestBody(required = false) ReviewAssignRequest request, Out<ValidReviewAssign> body)
            throws InvalidClaimException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidClaimException("Name the user to assign the review to.");
        }
        body.set(new ValidReviewAssign(user));
    }
}
