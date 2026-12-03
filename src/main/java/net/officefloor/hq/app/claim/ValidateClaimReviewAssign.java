package net.officefloor.hq.app.claim;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateClaimReviewAssign {
    public void validate(@RequestBody @Valid ClaimReviewAssignRequest request, Out<ClaimReviewAssign> body) {
        body.set(new ClaimReviewAssign(request.user().trim(),
                request.assignee() == null ? "" : request.assignee().trim()));
    }
}
