package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a retirement's date (blank, or a real yyyy-mm-dd date) before anything is written. */
public class ValidateRetire {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) RetireRequest request, Out<RetireFields> fields)
            throws InvalidSheetRequestException {
        String raw = request == null || request.from() == null ? "" : request.from().trim();
        if (raw.isEmpty()) {
            fields.set(new RetireFields(null));
            return;
        }
        try {
            fields.set(new RetireFields(LocalDate.parse(raw, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
    }
}
