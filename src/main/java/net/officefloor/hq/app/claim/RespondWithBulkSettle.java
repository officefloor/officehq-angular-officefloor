package net.officefloor.hq.app.claim;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims a bulk settle settled and refused. */
public class RespondWithBulkSettle {
    public void respond(@Parameter BulkSettleResponse result, ObjectResponse<BulkSettleResponse> response) {
        response.send(result);
    }
}
