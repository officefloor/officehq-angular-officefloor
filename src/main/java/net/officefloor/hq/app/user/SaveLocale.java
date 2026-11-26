package net.officefloor.hq.app.user;

import net.officefloor.hq.app.sheet.SheetAudit;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.HttpHeaderParameter;

/** Saves the signed-in user's locale (no audit record). */
public class SaveLocale {
    public void save(@Val UserLocale locale, @HttpHeaderParameter(SheetAudit.USER_HEADER) String user,
            UserLocaleRepository repository) throws InvalidLocaleException {
        if (user == null || user.isBlank()) {
            throw new InvalidLocaleException("Sign in first");
        }
        repository.save(user, locale.locale());
    }
}
