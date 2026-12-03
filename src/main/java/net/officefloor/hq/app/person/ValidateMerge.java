package net.officefloor.hq.app.person;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate that the person to merge into is chosen before anything is written. */
public class ValidateMerge {
    public void validate(@RequestBody(required = false) MergeRequest request, Out<MergeFields> fields)
            throws InvalidSheetRequestException {
        if (request == null || request.intoId() == null) {
            throw new InvalidSheetRequestException("Choose the person to merge into.");
        }
        fields.set(new MergeFields(request.intoId()));
    }
}
