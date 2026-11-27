package net.officefloor.hq.app.user;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Save a user's locale (en or de); another is refused. Writes no audit line. */
public class ApplyUserLocale {
    public void apply(@PathVariable("user") String user, @RequestBody LocaleRequest request, UserLocales locales,
            ObjectResponse<LocaleResponse> response) throws InvalidSheetException {
        String name = UserNames.check(user);
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (!UserLocales.LOCALES.contains(locale)) {
            throw new InvalidSheetException("The locale must be en or de.");
        }
        locales.set(name, locale);
        response.send(new LocaleResponse(name, locale));
    }
}
