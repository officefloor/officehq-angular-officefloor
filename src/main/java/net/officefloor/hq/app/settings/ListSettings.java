package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** GET /api/sheets/{sheetId}/settings: the sheet's roles and clerk limit. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId, SettingsStore store,
            ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        response.send(store.load(SheetIds.check(sheetId)));
    }
}
