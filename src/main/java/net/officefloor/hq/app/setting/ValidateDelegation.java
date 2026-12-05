package net.officefloor.hq.app.setting;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads a delegation; refuses a blank user name or a date that is not yyyy-mm-dd (blank dates are kept for the sheet's today). */
public class ValidateDelegation {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void validate(@RequestBody DelegationRequest request, Out<DelegationRequest> body)
            throws InvalidSettingException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) {
            throw new InvalidSettingException("The user name must not be blank.");
        }
        String from = date(request.from(), "from-date");
        String to = date(request.to(), "to-date");
        body.set(new DelegationRequest(user, from, to));
    }

    private static String date(String value, String what) throws InvalidSettingException {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) return "";
        try {
            return LocalDate.parse(v, ISO).toString();
        } catch (DateTimeParseException e) {
            throw new InvalidSettingException("The " + what + " must be a date (yyyy-mm-dd), or blank.");
        }
    }
}
