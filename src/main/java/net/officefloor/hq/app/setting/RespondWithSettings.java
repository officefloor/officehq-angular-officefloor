package net.officefloor.hq.app.setting;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the sheet's settings: its clerk limit and the roles it assigns. */
public class RespondWithSettings {
    public void respond(@PathVariable("sheetId") String sheetId, SettingsRepository repository,
            ObjectResponse<SettingsResponse> response) {
        response.send(SettingsResponse.of(sheetId.trim(), repository));
    }
}
