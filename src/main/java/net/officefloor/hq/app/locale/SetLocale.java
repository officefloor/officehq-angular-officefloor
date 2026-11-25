package net.officefloor.hq.app.locale;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.RequestBody;

/** PUT /api/locale: save the signed-in user's display locale (no audit line: it changes no sheet). */
public class SetLocale {
    public void set(@RequestBody UserLocale request, LocaleStore store, ObjectResponse<UserLocale> response)
            throws InvalidSheetException {
        String user = request == null || request.user() == null ? "" : request.user().trim();
        if (user.isEmpty()) throw new InvalidSheetException("Sign in first.");
        String locale = request.locale() == null ? "" : request.locale().trim();
        if (locale.isEmpty()) locale = LocaleStore.DEFAULT;
        if (!LocaleStore.LOCALES.contains(locale)) throw new InvalidSheetException("Choose en or de.");
        store.set(user, locale);
        response.send(new UserLocale(user, store.of(user)));
    }
}
