package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** A user's locale must be one of those a user may choose. */
public class ValidateUserLocale {
    public void validate(@PathVariable("userName") String userName, @RequestBody UserLocaleRequest request,
            Out<UserLocaleResponse> chosen) throws InvalidLocaleException {
        String user = userName == null ? "" : userName.trim();
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (user.isEmpty() || !LocaleRepository.LOCALES.contains(locale)) {
            throw new InvalidLocaleException(locale);
        }
        chosen.set(new UserLocaleResponse(user, locale));
    }
}
