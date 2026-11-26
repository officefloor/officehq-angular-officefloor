package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a holiday: a real date yyyy-MM-dd. */
public class ValidateHoliday {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody HolidayRequest request, Out<ValidHoliday> holiday)
            throws InvalidHolidayException {
        String text = request == null || request.date() == null ? "" : request.date().trim();
        try {
            holiday.set(new ValidHoliday(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidHolidayException("Enter a date as yyyy-mm-dd");
        }
    }
}
