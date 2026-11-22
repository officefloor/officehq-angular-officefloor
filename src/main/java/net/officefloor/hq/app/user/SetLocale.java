package net.officefloor.hq.app.user;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Choose the user's display locale. Display only: no audit line. */
public class SetLocale {
    public void put(@PathVariable("user") String user, @RequestBody LocaleRequest request, LocaleRepository repository,
            ObjectResponse<LocaleResponse> response) throws InvalidLocaleException {
        String who = user == null ? "" : user.trim();
        if (who.isEmpty()) {
            throw new InvalidLocaleException("Sign in first");
        }
        if (who.length() > 200) {
            throw new InvalidLocaleException("A user name is at most 200 characters");
        }
        String locale = request == null || request.locale() == null ? "" : request.locale().trim();
        if (!LocaleRepository.LOCALES.contains(locale)) {
            throw new InvalidLocaleException("The locale must be en or de");
        }
        repository.setLocale(who, locale);
        response.send(new LocaleResponse(who, locale));
    }
}
