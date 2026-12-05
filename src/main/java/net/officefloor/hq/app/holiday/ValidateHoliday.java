package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the holiday; refuses a date that is not a date (yyyy-mm-dd). */
public class ValidateHoliday {
    public void validate(@RequestBody HolidayRequest request, Out<ValidHoliday> body) throws InvalidHolidayException {
        String t = request == null || request.date() == null ? "" : request.date().trim();
        try {
            if (!t.matches("\\d{4}-\\d{2}-\\d{2}")) throw new DateTimeParseException("", t, 0);
            body.set(new ValidHoliday(LocalDate.parse(t)));
        } catch (DateTimeParseException e) {
            throw new InvalidHolidayException("The holiday must be a date (yyyy-mm-dd).");
        }
    }
}
