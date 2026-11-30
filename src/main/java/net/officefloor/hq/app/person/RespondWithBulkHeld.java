package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people were held, and those people. */
public class RespondWithBulkHeld {
    public void respond(@Val BulkHeld result, ObjectResponse<BulkHeld> response) {
        response.send(result);
    }
}
