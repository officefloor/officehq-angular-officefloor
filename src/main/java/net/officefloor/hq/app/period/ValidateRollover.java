package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the fiscal year to roll over and check it before anything is loaded or written: a year, yyyy.
 *  Publishes the old year and the next fiscal year, whose periods the fiscal year generator makes. */
public class ValidateRollover {

    public void validate(@RequestBody GenerateFiscalYearRequest request, Out<RolloverYear> old, Out<FiscalYear> next)
            throws InvalidPeriodException {
        String t = request == null || request.year() == null ? "" : request.year().trim();
        if (!t.matches("[0-9]{4}")) {
            throw new InvalidPeriodException("The fiscal year must be a year (yyyy).");
        }
        int year = Integer.parseInt(t);
        old.set(new RolloverYear(year));
        next.set(new FiscalYear(year + 1));
    }
}
