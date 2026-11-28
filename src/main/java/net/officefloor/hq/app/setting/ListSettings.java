package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's roles and settings. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, SettingRepository settings,
            ObjectResponse<SettingsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(new SettingsResponse(settings.roles(id), settings.get(id, SettingRepository.CLERK_LIMIT),
                settings.floor(id).toPlainString(), settings.terms(id), settings.latePct(id).toPlainString(), settings.policyDateSet(id), settings.periodNumberingFromSet(id)));
    }
}
