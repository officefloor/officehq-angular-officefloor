package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/sheets/{sheetId}/my-role: the signed-in user's role on the sheet; records nothing. */
public class LoadMyRole {
    public void load(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, SettingsStore store,
            ObjectResponse<MyRole> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(new MyRole(store.role(sheet, SignedInUser.name(user))));
    }
}
