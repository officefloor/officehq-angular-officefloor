package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import net.officefloor.hq.app.asof.AsOfHistory;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/settings: the sheet's roles and clerk limit. */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = AsOfHistory.HEADER, required = false) String asOf,
            @RequestHeader(name = AsOfHistory.PREVIEW_HEADER, required = false) String preview, AsOfHistory history, SettingsStore store,
            ObjectResponse<Settings> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(history.read(sheet, asOf, preview, () -> store.load(sheet)));
    }
}
