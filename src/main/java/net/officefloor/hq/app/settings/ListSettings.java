package net.officefloor.hq.app.settings;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/settings: the sheet's clerk limit and roles. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, SettingsStore store,
            ObjectResponse<Settings> response) {
        response.send(store.get(sheetId == null ? "" : sheetId.trim()));
    }
}
