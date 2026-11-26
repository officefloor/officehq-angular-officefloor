package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a review assignment: the user is not blank. */
public class ValidateReviewAssign {
    public void validate(@RequestBody ReviewAssignRequest request, Out<ValidReviewAssign> assign)
            throws InvalidClaimStatusException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidClaimStatusException("Enter the user to assign the review to", false);
        }
        assign.set(new ValidReviewAssign(user));
    }
}
