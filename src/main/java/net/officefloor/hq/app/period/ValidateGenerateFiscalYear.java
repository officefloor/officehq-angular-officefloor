package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the fiscal year to generate and check it before anything is loaded or written: a year, yyyy. */
public class ValidateGenerateFiscalYear {

    public void validate(@RequestBody GenerateFiscalYearRequest request, Out<FiscalYear> body)
            throws InvalidPeriodException {
        String t = request == null || request.year() == null ? "" : request.year().trim();
        if (!t.matches("[0-9]{4}")) {
            throw new InvalidPeriodException("The fiscal year must be a year (yyyy).");
        }
        body.set(new FiscalYear(Integer.parseInt(t)));
    }
}
