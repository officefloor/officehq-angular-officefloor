package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** The user's locale (en when never chosen). */
public class LoadUserLocale {
    public void load(@PathVariable("userName") String userName, LocaleRepository repository,
            Out<UserLocaleResponse> found) {
        String user = userName == null ? "" : userName.trim();
        found.set(new UserLocaleResponse(user, repository.locale(user)));
    }
}
