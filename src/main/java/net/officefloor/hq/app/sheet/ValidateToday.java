package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate the new today (a real yyyy-mm-dd date) before anything is written. */
public class ValidateToday {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody TodayRequest request, Out<LocalDate> today)
            throws InvalidSheetRequestException {
        String raw = request == null || request.today() == null ? "" : request.today().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a date.");
        }
        try {
            today.set(LocalDate.parse(raw, ISO));
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
    }
}
