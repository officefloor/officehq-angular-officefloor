package net.officefloor.hq.app.setting;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's settings: its clerk limit and the roles set on it. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, SettingRepository repository,
            ObjectResponse<SettingsResponse> response) {
        response.send(SettingsResponse.of(sheetId == null ? "" : sheetId.trim(), repository));
    }
}
