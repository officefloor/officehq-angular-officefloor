package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the settings and check them before anything is loaded or written. */
public class ValidateSettings {

    private static final Pattern LIMIT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void validate(@RequestBody SettingsRequest request, Out<SettingsInput> body) throws InvalidSettingException {
        String limit = request == null || request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        if (limit.isEmpty()) {
            body.set(new SettingsInput(null));
            return;
        }
        if (!LIMIT.matcher(limit).matches()) {
            throw new InvalidSettingException("The clerk limit must be a number of 0.00 or more, with up to two decimals, or blank.");
        }
        body.set(new SettingsInput(new BigDecimal(limit).setScale(2)));
    }
}
