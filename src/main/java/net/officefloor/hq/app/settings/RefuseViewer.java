package net.officefloor.hq.app.settings;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * The first step of every change a viewer may not make: refuses, writing nothing, when the signed-in
 * user's role on the sheet is viewer, or when the sheet is archived. A viewer sees every screen and
 * figure but changes nothing; so does everyone on an archived sheet.
 */
public class RefuseViewer {
    public void refuse(@PathVariable("sheetId") String sheetId,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, SettingsStore settings)
            throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        if (settings.isArchived(sheet)) {
            throw new InvalidSheetRequestException("The sheet is archived: nothing on it can be changed.");
        }
        if (settings.isViewer(sheet, SignedInUser.name(user))) {
            throw new InvalidSheetRequestException("A viewer may not change anything.");
        }
    }
}
