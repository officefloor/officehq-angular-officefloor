package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Checks a save of the settings: a signed-in user, a loaded sheet, a clerk limit of 0.00 or more (blank for none). */
public class ValidateSettings {

    private static final Pattern MONEY = Pattern.compile("\\d{1,9}(\\.\\d{1,2})?");

    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody SettingsRequest request,
            SettingRepository repository, Out<ValidSettings> settings) throws InvalidSettingException {
        String id = sheetId == null ? "" : sheetId.trim();
        String by = request == null || request.user() == null ? "" : request.user().trim();
        String limit = request == null || request.clerkLimit() == null ? "" : request.clerkLimit().trim();
        if (by.isEmpty() || by.length() > 200) {
            throw new InvalidSettingException("Sign in first.");
        }
        if (id.isEmpty() || !repository.sheetExists(id)) {
            throw new InvalidSettingException("Load the sheet first.");
        }
        if (!limit.isEmpty() && !MONEY.matcher(limit).matches()) {
            throw new InvalidSettingException("Enter a clerk limit of 0.00 or more, with at most two decimals.");
        }
        String value = limit.isEmpty() ? null
                : new BigDecimal(limit).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        settings.set(new ValidSettings(by, id, value));
    }
}
