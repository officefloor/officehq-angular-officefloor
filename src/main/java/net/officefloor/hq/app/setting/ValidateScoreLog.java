package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the score log switch; refuses anything but "on" or blank (off). */
public class ValidateScoreLog {
    public void validate(@RequestBody SettingRequest request, Out<ScoreLog> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new ScoreLog(false));
            return;
        }
        if (!value.equals("on")) {
            throw new InvalidSettingException("The score log must be on, or blank.");
        }
        body.set(new ScoreLog(true));
    }
}
