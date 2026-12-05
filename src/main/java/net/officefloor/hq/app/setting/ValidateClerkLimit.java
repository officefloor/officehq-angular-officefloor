package net.officefloor.hq.app.setting;

import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the clerk limit; refuses one that is not money of 0.00 or more with up to two decimals (blank: no limit). */
public class ValidateClerkLimit {
    private static final Pattern MONEY = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");

    public void validate(@RequestBody SettingRequest request, Out<ClerkLimit> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new ClerkLimit(null));
            return;
        }
        if (!MONEY.matcher(value).matches()) {
            throw new InvalidSettingException(
                    "The clerk limit must be an amount of 0.00 or more, with up to two decimals, or blank.");
        }
        String[] parts = value.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        body.set(new ClerkLimit(Long.parseLong(parts[0]) * 100 + Long.parseLong(frac)));
    }
}
