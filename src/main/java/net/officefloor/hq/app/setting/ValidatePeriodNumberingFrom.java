package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the period numbering from-date; refuses one that is not a real yyyy-mm-dd date (blank: off). */
public class ValidatePeriodNumberingFrom {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody SettingRequest request, Out<PeriodNumberingFrom> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new PeriodNumberingFrom(null));
            return;
        }
        try {
            body.set(new PeriodNumberingFrom(LocalDate.parse(value, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The period numbering from-date must be a date (yyyy-mm-dd), or blank.");
        }
    }
}
