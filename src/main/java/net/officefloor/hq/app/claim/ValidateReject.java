package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the rejection's reason from the body, trimmed; a blank reason is refused. */
public class ValidateReject {
    public void validate(@RequestBody(required = false) RejectRequest request, Out<RejectRequest> body)
            throws InvalidClaimException {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidClaimException("A rejection needs a reason.");
        }
        body.set(new RejectRequest(reason));
    }
}
