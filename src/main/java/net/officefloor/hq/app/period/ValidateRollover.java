package net.officefloor.hq.app.period;

import jakarta.validation.Valid;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks the shape of a rollover: the year must be a year (yyyy). */
public class ValidateRollover {
    public void validate(@RequestBody @Valid RolloverRequest request, Out<ValidRollover> body)
            throws InvalidPeriodException {
        String year = request.year() == null ? "" : request.year().trim();
        if (!year.matches("\\d{4}")) {
            throw new InvalidPeriodException("The year must be a year (yyyy).");
        }
        body.set(new ValidRollover(request.user().trim(), Integer.parseInt(year)));
    }
}
