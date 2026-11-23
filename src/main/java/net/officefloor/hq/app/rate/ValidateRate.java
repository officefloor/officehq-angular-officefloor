package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the rate and check it before anything is loaded or written. */
public class ValidateRate {

    public void validate(@RequestBody RateRequest request, Out<RateInput> body) throws InvalidRateException {
        body.set(RateRules.check(request));
    }
}
