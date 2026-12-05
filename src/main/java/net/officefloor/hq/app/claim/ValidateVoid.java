package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the void's reason from the body (if any), trimmed; null when none was given. */
public class ValidateVoid {
    public void validate(@RequestBody(required = false) VoidRequest request, Out<VoidRequest> body) {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        body.set(new VoidRequest(reason.isEmpty() ? null : reason));
    }
}
