package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Saves the user's locale. It is the user's own choice of how figures are shown, not a change to the
 * sheet's data, so it writes no audit line. An unknown locale is refused and changes nothing.
 */
public class SaveUserLocale {
    public void save(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            @RequestBody UserLocale request, SheetRepository repository, ObjectResponse<UserLocale> response)
            throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (user.isEmpty() || user.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        if (id.isEmpty() || !repository.exists(id)) {
            throw new InvalidSheetException("Load the sheet first");
        }
        if (!UserLocale.CHOICES.contains(locale)) {
            throw new InvalidSheetException("Choose en or de");
        }
        repository.setLocale(id, user, locale);
        response.send(new UserLocale(locale));
    }
}
