package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the rounding mode; refuses anything but half-up or half-even (blank: none, claims round by the policy date). */
public class ValidateRounding {
    public void validate(@RequestBody SettingRequest request, Out<Rounding> body, Out<SettingFrom> from) throws InvalidSettingException {
        from.set(SettingFrom.of(request));
        String value = request == null || request.value() == null ? "" : request.value().trim();
        switch (value) {
            case "" -> body.set(new Rounding(null));
            case "half-up" -> body.set(new Rounding(SettingsRepository.ROUNDING_HALF_UP));
            case "half-even" -> body.set(new Rounding(SettingsRepository.ROUNDING_HALF_EVEN));
            default -> throw new InvalidSettingException("The rounding mode must be half-up or half-even, or blank.");
        }
    }
}
