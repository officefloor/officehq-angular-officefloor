package net.officefloor.hq.app.setting;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The sheet's settings. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<SettingsResponse> response) {
        response.send(SettingsResponse.of(sheetId == null ? "" : sheetId.trim(), repository));
    }
}
