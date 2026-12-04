package net.officefloor.hq.app.locale;

import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/user-locale/{sheetId}: save the signed-in user's locale on the sheet. It is the user's own
 * display choice: it changes nothing on the sheet and is not audited (so it is outside /api/sheets/, which
 * an archived sheet, a viewer role or an as-of date would refuse). Refused for a locale other than en or de.
 */
public class SaveUserLocale {
    public void save(@PathVariable("sheetId") String sheetId, @RequestBody LocaleRequest request,
            LocaleStore locales, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<UserLocale> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (!LocaleStore.LOCALES.contains(locale)) {
            throw new InvalidSheetRequestException("Choose the locale en or de.");
        }
        locales.save(sheet, SignedInUser.name(user), locale);
        response.send(new UserLocale(locale));
    }
}
