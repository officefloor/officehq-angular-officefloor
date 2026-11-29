package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with whether the user now watches the person. */
public class RespondWithWatch {
    public void respond(@Val WatchResponse watch, ObjectResponse<WatchResponse> response) {
        response.send(watch);
    }
}
