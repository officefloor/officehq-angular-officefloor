package net.officefloor.hq.app.locale;

import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Save a user's locale (one of the known ones). Not audited: it changes only how that user's screen shows figures. */
public class SetLocale {
    public void set(@PathVariable("user") String user, @RequestBody LocaleRequest request, LocaleRepository locales,
            ObjectResponse<LocaleResponse> response) throws InvalidSheetException {
        String by = SheetIds.user(user);
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (!LocaleRepository.KNOWN.contains(locale)) throw new InvalidSheetException("Choose a known locale.");
        locales.set(by, locale);
        response.send(new LocaleResponse(by, locale));
    }
}
