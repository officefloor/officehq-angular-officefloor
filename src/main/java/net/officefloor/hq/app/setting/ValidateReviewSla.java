package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the review SLA; refuses one that is not a whole number of days, 0 or more (blank: none). */
public class ValidateReviewSla {
    public void validate(@RequestBody SettingRequest request, Out<ReviewSla> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new ReviewSla(null));
            return;
        }
        if (!value.matches("\\d{1,5}")) {
            throw new InvalidSettingException("The review SLA must be a whole number of days, 0 or more, or blank.");
        }
        body.set(new ReviewSla(Integer.parseInt(value)));
    }
}
