package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the maximum of open claims per person; refuses one that is not a whole number, 0 or more (blank: none). */
public class ValidateMaxOpen {
    public void validate(@RequestBody SettingRequest request, Out<MaxOpen> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new MaxOpen(null));
            return;
        }
        if (!value.matches("\\d{1,5}")) {
            throw new InvalidSettingException("The maximum of open claims must be a whole number, 0 or more, or blank.");
        }
        body.set(new MaxOpen(Integer.parseInt(value)));
    }
}
