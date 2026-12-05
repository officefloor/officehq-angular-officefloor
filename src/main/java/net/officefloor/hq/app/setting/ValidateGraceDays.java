package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the grace days; refuses one that is not a whole number of days, 0 or more (blank: off). */
public class ValidateGraceDays {
    public void validate(@RequestBody SettingRequest request, Out<GraceDays> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new GraceDays(null));
            return;
        }
        if (!value.matches("\\d{1,5}")) {
            throw new InvalidSettingException("The grace days must be a whole number of days, 0 or more, or blank.");
        }
        body.set(new GraceDays(Integer.parseInt(value)));
    }
}
