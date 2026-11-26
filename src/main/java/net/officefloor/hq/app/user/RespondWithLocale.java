package net.officefloor.hq.app.user;

import net.officefloor.hq.app.sheet.SheetAudit;
import net.officefloor.web.HttpHeaderParameter;
import net.officefloor.web.ObjectResponse;

/** Sends the signed-in user's stored locale (en when never chosen). */
public class RespondWithLocale {
    public void respond(@HttpHeaderParameter(SheetAudit.USER_HEADER) String user, UserLocaleRepository repository,
            ObjectResponse<UserLocale> response) {
        response.send(new UserLocale(repository.find(user)));
    }
}
