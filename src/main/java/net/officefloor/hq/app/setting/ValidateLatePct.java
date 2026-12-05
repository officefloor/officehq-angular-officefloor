package net.officefloor.hq.app.setting;

import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the late percent; refuses one that is not a percent of 0.00 or more with up to two decimals (blank: 0.00). */
public class ValidateLatePct {
    private static final Pattern PCT = Pattern.compile("\\d{1,6}(\\.\\d{1,2})?");

    public void validate(@RequestBody SettingRequest request, Out<LatePct> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new LatePct(SettingsRepository.DEFAULT_LATE_PCT));
            return;
        }
        if (!PCT.matcher(value).matches()) {
            throw new InvalidSettingException(
                    "The late percent must be a percent of 0.00 or more, with up to two decimals.");
        }
        String[] parts = value.split("\\.");
        String frac = parts.length > 1 ? (parts[1] + "00").substring(0, 2) : "00";
        body.set(new LatePct(Long.parseLong(parts[0]) * 100 + Long.parseLong(frac)));
    }
}
