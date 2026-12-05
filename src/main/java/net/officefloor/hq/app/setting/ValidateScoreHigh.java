package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the high score threshold; refuses one that is not a whole number (blank: none). */
public class ValidateScoreHigh {
    public void validate(@RequestBody SettingRequest request, Out<ScoreHigh> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new ScoreHigh(null));
            return;
        }
        if (!value.matches("-?\\d{1,9}")) {
            throw new InvalidSettingException("The high score threshold must be a whole number, or blank.");
        }
        body.set(new ScoreHigh(Integer.parseInt(value)));
    }
}
