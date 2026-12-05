package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims a bulk void voided and refused. */
public class RespondWithBulkVoid {
    public void respond(@Parameter BulkVoidResponse result, ObjectResponse<BulkVoidResponse> response) {
        response.send(result);
    }
}
