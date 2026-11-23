package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the holiday and check its date is a real date before anything is loaded or written. */
public class ValidateHoliday {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody HolidayRequest request, Out<Holiday> body) throws InvalidSettingException {
        String text = request == null || request.date() == null ? "" : request.date().trim();
        if (text.isEmpty()) {
            throw new InvalidSettingException("Give the holiday's date (yyyy-mm-dd).");
        }
        try {
            body.set(new Holiday(LocalDate.parse(text, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The holiday must be a real date (yyyy-mm-dd).");
        }
    }
}
