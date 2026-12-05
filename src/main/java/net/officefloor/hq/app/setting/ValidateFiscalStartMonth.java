package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the fiscal year start month; refuses anything but a whole month 1 to 12. */
public class ValidateFiscalStartMonth {
    public void validate(@RequestBody SettingRequest request, Out<FiscalStartMonth> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (!value.matches("\\d{1,2}") || Integer.parseInt(value) < 1 || Integer.parseInt(value) > 12) {
            throw new InvalidSettingException("The fiscal year start month must be a month from 1 to 12.");
        }
        body.set(new FiscalStartMonth(Integer.parseInt(value)));
    }
}
