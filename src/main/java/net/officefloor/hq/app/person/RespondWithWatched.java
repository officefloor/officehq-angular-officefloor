package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithWatched {
    public void respond(@Val WatchedResponse watched, ObjectResponse<WatchedResponse> response) {
        response.send(watched);
    }
}
