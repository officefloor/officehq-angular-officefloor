package net.officefloor.hq.app.person;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validate a flag (a reason that is not blank, an until-date blank or a real yyyy-mm-dd) before anything is written. */
public class ValidateFlag {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody(required = false) FlagRequest request, Out<FlagFields> fields)
            throws InvalidSheetRequestException {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty()) {
            throw new InvalidSheetRequestException("Enter a reason for the flag.");
        }
        if (reason.length() > 500) {
            throw new InvalidSheetRequestException("A flag's reason is at most 500 characters.");
        }
        String raw = request.until() == null ? "" : request.until().trim();
        LocalDate until = null;
        if (!raw.isEmpty()) {
            try {
                until = LocalDate.parse(raw, ISO);
            } catch (DateTimeParseException e) {
                throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
            }
        }
        fields.set(new FlagFields(reason, until));
    }
}
