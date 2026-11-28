package net.officefloor.hq.app.locale;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** A user's locale ("en" unless chosen). */
public class GetLocale {
    public void get(@PathVariable("user") String user, LocaleRepository locales,
            ObjectResponse<LocaleResponse> response) throws InvalidSheetException {
        String by = SheetIds.user(user);
        response.send(new LocaleResponse(by, locales.of(by)));
    }
}
