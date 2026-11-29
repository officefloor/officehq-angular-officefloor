package net.officefloor.hq.app.setting;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the sheet's settings as they are now. */
public class RespondWithSettings {
    public void respond(@Val ValidSettings settings, SettingRepository repository,
            ObjectResponse<SettingsResponse> response) {
        response.send(SettingsResponse.of(settings.sheetId(), repository));
    }
}
