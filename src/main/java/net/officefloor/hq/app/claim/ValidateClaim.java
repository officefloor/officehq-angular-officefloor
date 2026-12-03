package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a claim's fields before anything is written. */
public class ValidateClaim {
    public void validate(@RequestBody ClaimRequest request, Out<ClaimFields> fields)
            throws InvalidSheetRequestException {
        fields.set(ClaimRules.check(request));
    }
}
