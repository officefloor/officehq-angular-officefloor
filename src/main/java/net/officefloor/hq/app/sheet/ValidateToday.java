package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the new today and check it is a real calendar date before anything is loaded or written. */
public class ValidateToday {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody TodayRequest request, Out<LocalDate> todayOut) throws InvalidTodayException {
        String text = request == null || request.today() == null ? "" : request.today().trim();
        if (text.isEmpty()) {
            throw new InvalidTodayException("Give a date for today.");
        }
        try {
            todayOut.set(LocalDate.parse(text, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidTodayException("Today must be a real date (yyyy-mm-dd).");
        }
    }
}
