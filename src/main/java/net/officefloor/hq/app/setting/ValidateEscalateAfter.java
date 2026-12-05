package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the escalation gap; refuses one that is not a whole number of days, 0 or more (blank: off). */
public class ValidateEscalateAfter {
    public void validate(@RequestBody SettingRequest request, Out<EscalateAfter> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new EscalateAfter(null));
            return;
        }
        if (!value.matches("\\d{1,5}")) {
            throw new InvalidSettingException("The escalation gap must be a whole number of days, 0 or more, or blank.");
        }
        body.set(new EscalateAfter(Integer.parseInt(value)));
    }
}
