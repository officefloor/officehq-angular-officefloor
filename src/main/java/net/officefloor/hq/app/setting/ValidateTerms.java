package net.officefloor.hq.app.setting;

import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the terms; refuses ones that are not a whole number of days, 0 or more (blank: the default 14). */
public class ValidateTerms {
    private static final Pattern DAYS = Pattern.compile("\\d{1,5}");

    public void validate(@RequestBody SettingRequest request, Out<Terms> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new Terms(SettingsRepository.DEFAULT_TERMS));
            return;
        }
        if (!DAYS.matcher(value).matches()) {
            throw new InvalidSettingException("The terms must be a whole number of days, 0 or more.");
        }
        body.set(new Terms(Integer.parseInt(value)));
    }
}
