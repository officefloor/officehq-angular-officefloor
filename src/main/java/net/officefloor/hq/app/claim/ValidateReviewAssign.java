package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the user a REVIEW claim is assigned to and check it is not blank before anything is loaded. */
public class ValidateReviewAssign {

    public void validate(@RequestBody ReviewAssignRequest request, Out<ReviewAssignee> userOut) throws InvalidClaimException {
        String user = request == null || request.user() == null ? ""
                : request.user().replaceAll("\\s+", " ").trim();
        if (user.isEmpty()) {
            throw new InvalidClaimException("Give the user the review is assigned to.");
        }
        userOut.set(new ReviewAssignee(user));
    }
}
