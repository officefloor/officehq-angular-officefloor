package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.history.AsOf;
import net.officefloor.hq.app.history.ChangeHistory;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The signed-in user's role on the sheet in every rule (a delegation in force counts as steward), as it
 * stood at the end of the as-of date when one is given.
 */
public class ShowRole {
    public void show(@PathVariable("sheetId") String sheetId, @RequestParam(value = "by", required = false) String by,
            @RequestParam(value = "asof", required = false) String asof, ChangeHistory history,
            SettingRepository settings, ObjectResponse<RoleResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String user = SheetIds.user(by);
        String role = AsOf.read(history, id, asof, () -> settings.role(id, user),
                jdbc -> new SettingRepository(jdbc).role(id, user));
        response.send(new RoleResponse(user, role));
    }
}
