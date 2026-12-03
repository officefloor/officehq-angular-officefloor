package net.officefloor.hq.app.period;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a generate of monthly periods before anything is written. */
public class ValidateGenerate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody GenerateRequest request, Out<GenerateFields> fields)
            throws InvalidSheetRequestException {
        LocalDate from = date(request == null ? null : request.from(), "from");
        LocalDate to = date(request.to(), "to");
        if (to.isBefore(from)) {
            throw new InvalidSheetRequestException("The to-date must be on or after the from-date.");
        }
        fields.set(new GenerateFields(from, to));
    }

    private static LocalDate date(String raw, String which) throws InvalidSheetRequestException {
        String t = raw == null ? "" : raw.trim();
        try {
            return LocalDate.parse(t, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a " + which + "-date as yyyy-mm-dd.");
        }
    }
}
