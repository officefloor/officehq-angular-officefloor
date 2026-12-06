package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the pending SLA; refuses one that is not a whole number of days, 0 or more (blank: none). */
public class ValidatePendingSla {
    public void validate(@RequestBody SettingRequest request, Out<PendingSla> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new PendingSla(null));
            return;
        }
        if (!value.matches("\\d{1,5}")) {
            throw new InvalidSettingException("The pending SLA must be a whole number of days, 0 or more, or blank.");
        }
        body.set(new PendingSla(Integer.parseInt(value)));
    }
}
