package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the rate; refuses a to-date before the from-date, a from- or to-date that is not a date (yyyy-mm-dd), or a grade other than A, B or C, or a percent that is not 0 or more with up to two decimals. */
public class ValidateRate {
    public void validate(@PathVariable("grade") String grade, @RequestBody RateRequest request,
            Out<ValidRate> body) throws InvalidRateException {
        body.set(RateRules.check(grade, request));
    }
}
