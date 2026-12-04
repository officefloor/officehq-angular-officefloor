package net.officefloor.hq.app.locale;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/** GET /api/user-locale/{sheetId}: the signed-in user's locale on the sheet (en unless chosen). */
public class LoadUserLocale {
    public void load(@PathVariable("sheetId") String sheetId, LocaleStore locales,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<UserLocale> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        response.send(new UserLocale(locales.localeOf(sheet, SignedInUser.name(user))));
    }
}
