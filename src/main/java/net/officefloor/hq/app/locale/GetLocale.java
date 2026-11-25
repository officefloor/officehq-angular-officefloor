package net.officefloor.hq.app.locale;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.RequestParam;

/** GET /api/locale?user=<name>: the user's display locale (en unless chosen). */
public class GetLocale {
    public void get(@RequestParam(value = "user", required = false) String user, LocaleStore store,
            ObjectResponse<UserLocale> response) {
        String by = user == null ? "" : user.trim();
        response.send(new UserLocale(by, by.isEmpty() ? LocaleStore.DEFAULT : store.of(by)));
    }
}
