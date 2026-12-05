package net.officefloor.hq.app.voidreason;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the void reason, trimmed; refuses a blank one. */
public class ValidateVoidReason {
    public void validate(@RequestBody(required = false) VoidReasonRequest request, Out<ValidVoidReason> body)
            throws InvalidVoidReasonException {
        String t = request == null || request.reason() == null ? "" : request.reason().trim();
        if (t.isEmpty()) throw new InvalidVoidReasonException("A void reason cannot be blank.");
        if (t.length() > 200) throw new InvalidVoidReasonException("A void reason is at most 200 characters.");
        body.set(new ValidVoidReason(t));
    }
}
