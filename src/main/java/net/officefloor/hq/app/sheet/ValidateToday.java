package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the new today from the body; refuses anything that is not a real yyyy-MM-dd date. */
public class ValidateToday {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody TodayRequest request, Out<LocalDate> today)
            throws InvalidTodayException {
        String text = request == null || request.today() == null ? "" : request.today().trim();
        try {
            today.set(LocalDate.parse(text, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException("Today must be a date (yyyy-mm-dd).");
        }
    }
}
