package net.officefloor.hq.app.user;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Respond with a user's locale (en unless chosen). */
public class LoadUserLocale {
    public void load(@PathVariable("user") String user, UserLocales locales, ObjectResponse<LocaleResponse> response)
            throws InvalidSheetException {
        String name = UserNames.check(user);
        response.send(new LocaleResponse(name, locales.get(name)));
    }
}
