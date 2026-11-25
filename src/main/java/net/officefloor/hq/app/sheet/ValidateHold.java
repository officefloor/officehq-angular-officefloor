package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a hold change: it must say whether the person is to be on hold. */
public class ValidateHold {
    public void validate(@RequestBody HoldRequest request, Out<ValidHold> hold) throws InvalidPersonException {
        if (request == null || request.held() == null) {
            throw new InvalidPersonException("Say whether the person is to be on hold");
        }
        hold.set(new ValidHold(request.held()));
    }
}
