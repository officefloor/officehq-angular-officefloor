package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a generate fiscal year request: the year is four digits (1000 to 9999). */
public class ValidateGenerateFiscalYear {
    public void validate(@RequestBody GenerateFiscalYearRequest request, Out<ValidGenerateFiscalYear> out)
            throws InvalidPeriodException {
        String text = request == null || request.year() == null ? "" : request.year().trim();
        if (!text.matches("[1-9]\\d{3}")) {
            throw new InvalidPeriodException("Enter a fiscal year as yyyy");
        }
        out.set(new ValidGenerateFiscalYear(Integer.parseInt(text)));
    }
}
