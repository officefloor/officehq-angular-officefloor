package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the void reason and refuse a blank one before anything is loaded or written. */
public class ValidateVoidReason {

    public void validate(@RequestBody VoidReasonRequest request, Out<VoidReason> body) throws InvalidSettingException {
        String reason = VoidReason.normalise(request == null ? null : request.reason());
        if (reason.isEmpty()) {
            throw new InvalidSettingException("Give the void reason's text.");
        }
        if (reason.length() > 255) {
            throw new InvalidSettingException("A void reason is at most 255 characters.");
        }
        body.set(new VoidReason(reason));
    }
}
