package net.officefloor.hq.app.setting;

import java.math.BigDecimal;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Change a sheet setting. clerk-limit takes an amount with at most two decimals, or blank for no limit. */
public class ChangeSetting {
    public void change(@PathVariable("sheetId") String sheetId, @RequestBody SettingRequest request,
            SheetRepository sheets, SettingRepository settings, Audit audit,
            ObjectResponse<SettingsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String key = request.key() == null ? "" : request.key().trim();
        if (!SettingRepository.CLERK_LIMIT.equals(key)) throw new InvalidSheetException("Unknown setting.");
        String raw = request.value() == null ? "" : request.value().trim();
        String value;
        if (raw.isEmpty()) {
            value = null;
        } else {
            if (!raw.matches("\\d{1,9}(\\.\\d{1,2})?"))
                throw new InvalidSheetException("Enter the clerk limit as an amount with at most two decimals, or leave it blank.");
            value = new BigDecimal(raw).setScale(2).toPlainString();
        }
        if (sheets.today(id) == null) throw new InvalidSheetException("Load the sheet first.");
        settings.set(id, key, value);
        audit.record("SETTING_CHANGED sheet=" + id + " by=" + by + " key=" + key + " value=" + (value == null ? "" : value));
        response.send(new SettingsResponse(settings.roles(id), value));
    }
}
