package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the policy date; refuses one that is not a real yyyy-mm-dd date (blank: the sheet's today). */
public class ValidatePolicyDate {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody SettingRequest request, Out<PolicyDate> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new PolicyDate(null));
            return;
        }
        try {
            body.set(new PolicyDate(LocalDate.parse(value, ISO)));
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The policy date must be a date (yyyy-mm-dd), or blank.");
        }
    }
}
