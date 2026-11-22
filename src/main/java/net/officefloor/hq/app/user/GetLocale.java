package net.officefloor.hq.app.user;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The user's display locale. */
public class GetLocale {
    public void get(@PathVariable("user") String user, LocaleRepository repository, ObjectResponse<LocaleResponse> response) {
        String who = user == null ? "" : user.trim();
        response.send(new LocaleResponse(who, who.isEmpty() ? LocaleRepository.DEFAULT : repository.localeOf(who)));
    }
}
