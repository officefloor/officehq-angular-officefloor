package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a rate before anything is written. */
public class ValidateRate {
    public void validate(@RequestBody RateRequest request, Out<RateFields> fields)
            throws InvalidSheetRequestException {
        fields.set(RateRules.check(request));
    }
}
