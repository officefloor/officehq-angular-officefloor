package net.officefloor.hq.app.locale;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the user's locale (en when never chosen). */
public class RespondWithLocale {
    public void respond(@PathVariable("user") String user, LocaleRepository repository,
            ObjectResponse<UserLocale> response) {
        String name = user == null ? "" : user.trim();
        response.send(new UserLocale(name, repository.find(name)));
    }
}
