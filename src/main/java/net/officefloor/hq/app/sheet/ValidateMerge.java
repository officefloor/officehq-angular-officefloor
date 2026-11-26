package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a merge: it must say whom the person is merged into. */
public class ValidateMerge {
    public void validate(@RequestBody MergeRequest request, Out<ValidMerge> merge) throws InvalidPersonException {
        if (request == null || request.intoId() == null || request.intoId() < 0) {
            throw new InvalidPersonException("Choose a person to merge into");
        }
        merge.set(new ValidMerge(request.intoId()));
    }
}
