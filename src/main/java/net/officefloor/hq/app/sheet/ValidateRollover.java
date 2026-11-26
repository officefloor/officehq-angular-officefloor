package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a rollover request: the year is four digits (1000 to 9999). */
public class ValidateRollover {
    public void validate(@RequestBody RolloverRequest request, Out<ValidRollover> out) throws InvalidPeriodException {
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("[1-9]\\d{3}")) {
            throw new InvalidPeriodException("Enter a fiscal year as yyyy");
        }
        out.set(new ValidRollover(Integer.parseInt(text)));
    }
}
