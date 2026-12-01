package net.officefloor.hq.app.locale;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithUserLocale {
    public void respond(@Val UserLocaleResponse locale, ObjectResponse<UserLocaleResponse> response) {
        response.send(locale);
    }
}
