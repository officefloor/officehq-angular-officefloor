package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a generate quarters request: the year is four digits (1000 to 9999). */
public class ValidateGenerateQuarters {
    public void validate(@RequestBody GenerateQuartersRequest request, Out<ValidGenerateQuarters> out)
            throws InvalidPeriodException {
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("[1-9]\\d{3}")) {
            throw new InvalidPeriodException("Enter a year as yyyy");
        }
        out.set(new ValidGenerateQuarters(Integer.parseInt(text)));
    }
}
