package net.officefloor.hq.app.settings;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

public class ValidateSettings {
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}(\\.\\d{1,2})?");

    public void validate(@RequestBody @Valid SettingsRequest request, Out<ValidSettings> body)
            throws InvalidSettingException {
        boolean limitChanged = request.clerkLimit() != null;
        BigDecimal limit = null;
        if (limitChanged) {
            String text = request.clerkLimit().trim();
            if (!text.isEmpty()) {
                if (!AMOUNT.matcher(text).matches()) {
                    throw new InvalidSettingException(
                            "The clerk limit must be 0.00 or more with up to two decimals, or blank for no limit.");
                }
                limit = new BigDecimal(text).setScale(2);
            }
        }
        BigDecimal floor = null;
        if (request.floor() != null) {
            String text = request.floor().trim();
            if (!AMOUNT.matcher(text).matches()) {
                throw new InvalidSettingException("The floor must be 0.00 or more with up to two decimals.");
            }
            floor = new BigDecimal(text).setScale(2);
        }
        body.set(new ValidSettings(request.user().trim(), limitChanged, limit, floor));
    }
}
