package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims a bulk reassign moved and refused. */
public class RespondWithBulkReassign {
    public void respond(@Parameter BulkReassignResponse result, ObjectResponse<BulkReassignResponse> response) {
        response.send(result);
    }
}
