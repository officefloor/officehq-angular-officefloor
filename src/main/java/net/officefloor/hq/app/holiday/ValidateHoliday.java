package net.officefloor.hq.app.holiday;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a holiday's date before anything is written (a date already listed is refused on save). */
public class ValidateHoliday {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody HolidayRequest request, Out<LocalDate> date)
            throws InvalidSheetRequestException {
        String t = request == null || request.date() == null ? "" : request.date().trim();
        try {
            date.set(LocalDate.parse(t, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a holiday date as yyyy-mm-dd.");
        }
    }
}
