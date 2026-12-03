package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a hold's dates (each blank, or a real yyyy-mm-dd date) before anything is written. */
public class ValidateHold {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) HoldRequest request, Out<HoldFields> fields)
            throws InvalidSheetRequestException {
        fields.set(new HoldFields(date(request == null ? null : request.from()),
                date(request == null ? null : request.to())));
    }

    private static LocalDate date(String value) throws InvalidSheetRequestException {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
    }
}
