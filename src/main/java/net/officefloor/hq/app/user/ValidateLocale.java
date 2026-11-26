package net.officefloor.hq.app.user;

import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Validates a locale choice: en or de. */
public class ValidateLocale {
    static final Set<String> LOCALES = Set.of("en", "de");

    public void validate(@RequestBody UserLocale request, Out<UserLocale> locale) throws InvalidLocaleException {
        String l = request == null || request.locale() == null ? "" : request.locale().trim();
        if (!LOCALES.contains(l)) {
            throw new InvalidLocaleException("A locale must be en or de");
        }
        locale.set(new UserLocale(l));
    }
}
