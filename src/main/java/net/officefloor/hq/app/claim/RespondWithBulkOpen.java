package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims a bulk open opened and refused. */
public class RespondWithBulkOpen {
    public void respond(@Parameter BulkOpenResponse result, ObjectResponse<BulkOpenResponse> response) {
        response.send(result);
    }
}
