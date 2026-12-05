package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the chosen locale; refuses a user name that is blank or a locale that is not one of the choices. */
public class ValidateLocale {
    public void validate(@PathVariable("user") String user, @RequestBody LocaleRequest request, Out<UserLocale> body)
            throws InvalidLocaleException {
        String name = user == null ? "" : user.trim();
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (name.isEmpty()) throw new InvalidLocaleException("Sign in to choose a locale.");
        if (!UserLocale.CHOICES.contains(locale)) {
            throw new InvalidLocaleException("The locale must be one of " + String.join(", ", UserLocale.CHOICES) + ".");
        }
        body.set(new UserLocale(name, locale));
    }
}
