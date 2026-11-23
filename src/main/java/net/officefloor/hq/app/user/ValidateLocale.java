package net.officefloor.hq.app.user;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the locale choice and check it (a signed-in user, en or de) before anything is written. */
public class ValidateLocale {

    public void validate(@RequestBody LocaleRequest request, HttpServletRequest http, Out<UserPref> choice)
            throws InvalidLocaleException {
        String user = Audit.user(http);
        if (user == null || user.isBlank()) {
            throw new InvalidLocaleException("Sign in to choose a locale.");
        }
        String locale = request == null || request.locale() == null ? "" : request.locale().trim().toLowerCase(Locale.ROOT);
        if (!UserPref.EN.equals(locale) && !UserPref.DE.equals(locale)) {
            throw new InvalidLocaleException("The locale must be en or de.");
        }
        choice.set(new UserPref(user, locale));
    }
}
