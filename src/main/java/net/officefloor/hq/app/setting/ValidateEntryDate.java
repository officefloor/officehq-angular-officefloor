package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the entry date; refuses one that is not a real yyyy-mm-dd date (blank: off). */
public class ValidateEntryDate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody SettingRequest request, Out<EntryDate> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new EntryDate(null));
            return;
        }
        try {
            body.set(new EntryDate(LocalDate.parse(value, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The entry date must be a date (yyyy-mm-dd), or blank.");
        }
    }
}
