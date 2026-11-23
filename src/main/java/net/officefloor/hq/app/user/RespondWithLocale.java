package net.officefloor.hq.app.user;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.web.ObjectResponse;

/** Respond with the signed-in user's locale as stored (en when never chosen). */
public class RespondWithLocale {

    public void respond(HttpServletRequest http, UserPrefRepository repository, ObjectResponse<LocaleResponse> response) {
        String user = Audit.user(http);
        response.send(new LocaleResponse(user == null || user.isBlank() ? UserPref.EN : repository.localeOf(user)));
    }
}
