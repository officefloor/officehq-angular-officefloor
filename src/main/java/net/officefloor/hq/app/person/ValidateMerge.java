package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the merge and check a person to merge into is chosen, before anything is loaded. */
public class ValidateMerge {

    public void validate(@RequestBody MergeRequest request, Out<MergeInput> inputOut) throws InvalidPersonException {
        if (request == null || request.intoId() == null) {
            throw new InvalidPersonException("Choose a person to merge into.");
        }
        inputOut.set(new MergeInput(request.intoId()));
    }
}
