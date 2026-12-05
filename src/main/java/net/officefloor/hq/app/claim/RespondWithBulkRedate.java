package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims a bulk re-date re-dated and refused. */
public class RespondWithBulkRedate {
    public void respond(@Parameter BulkRedateResponse result, ObjectResponse<BulkRedateResponse> response) {
        response.send(result);
    }
}
