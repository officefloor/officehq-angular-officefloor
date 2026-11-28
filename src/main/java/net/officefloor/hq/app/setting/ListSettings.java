package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/** The sheet's roles and settings (as they stood at the end of the as-of date, when given;
 * the parent sheet is always the one named now). */
public class ListSettings {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            SettingRepository settings, ObjectResponse<SettingsResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        response.send(AsOf.read(history, id, asof, () -> SettingsResponse.of(id, settings),
                jdbc -> SettingsResponse.of(id, new SettingRepository(jdbc)).withParent(settings.parentSet(id))));
    }
}
