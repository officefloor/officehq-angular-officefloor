package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a void reason: trimmed, not blank, at most 200 characters. */
public class ValidateVoidReason {
    public void validate(@RequestBody VoidReasonRequest request, Out<ValidVoidReason> reason)
            throws InvalidVoidReasonException {
        String text = request == null || request.reason() == null ? "" : request.reason().trim();
        if (text.isEmpty()) {
            throw new InvalidVoidReasonException("Enter a void reason");
        }
        if (text.length() > 200) {
            throw new InvalidVoidReasonException("A void reason is at most 200 characters");
        }
        reason.set(new ValidVoidReason(text));
    }
}
