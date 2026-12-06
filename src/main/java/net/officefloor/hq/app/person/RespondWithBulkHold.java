package net.officefloor.hq.app.person;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people a bulk hold held. */
public class RespondWithBulkHold {
    public void respond(@Parameter BulkHoldResponse result, ObjectResponse<BulkHoldResponse> response) {
        response.send(result);
    }
}
