package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a generate-quarters request; refuses a year that is not four digits (yyyy). */
public class ValidateGenerateQuarters {
    public void validate(@RequestBody GenerateQuartersRequest request, Out<QuarterYear> body)
            throws InvalidPeriodException {
        String t = request == null || request.year() == null ? "" : request.year().trim();
        if (!t.matches("\\d{4}")) {
            throw new InvalidPeriodException("The year must be a year (yyyy).");
        }
        body.set(new QuarterYear(Integer.parseInt(t)));
    }
}
