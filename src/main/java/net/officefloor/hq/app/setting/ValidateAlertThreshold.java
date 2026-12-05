package net.officefloor.hq.app.setting;

import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the alert threshold; refuses one that is not money of 0.00 or more with up to two decimals (blank: off). */
public class ValidateAlertThreshold {
    private static final Pattern MONEY = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void validate(@RequestBody SettingRequest request, Out<AlertThreshold> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new AlertThreshold(null));
            return;
        }
        if (!MONEY.matcher(value).matches()) {
            throw new InvalidSettingException(
                    "The alert threshold must be an amount of 0.00 or more, with up to two decimals, or blank.");
        }
        String[] parts = value.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        body.set(new AlertThreshold(Long.parseLong(parts[0]) * 100 + Long.parseLong(frac)));
    }
}
