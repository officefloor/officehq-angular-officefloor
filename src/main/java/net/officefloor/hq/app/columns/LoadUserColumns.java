package net.officefloor.hq.app.columns;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/user-columns/{sheetId}: the people-list columns the signed-in user has switched off on the sheet. */
public class LoadUserColumns {
    public void load(@PathVariable("sheetId") String sheetId, ColumnStore columns,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<UserColumns> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(new UserColumns(columns.hiddenOf(sheet, SignedInUser.name(user))));
    }
}
