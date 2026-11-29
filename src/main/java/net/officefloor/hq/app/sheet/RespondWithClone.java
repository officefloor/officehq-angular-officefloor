package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with the clone made. */
public class RespondWithClone {
    public void respond(@Val CloneResponse cloned, ObjectResponse<CloneResponse> response) {
        response.send(cloned);
    }
}
