package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the hold and check it says whether to hold or release, before anything is loaded. */
public class ValidateHold {

    public void validate(@RequestBody HoldRequest request, Out<HoldInput> inputOut) throws InvalidPersonException {
        if (request == null || request.hold() == null) {
            throw new InvalidPersonException("Say whether to hold or release the person.");
        }
        inputOut.set(new HoldInput(request.hold()));
    }
}
