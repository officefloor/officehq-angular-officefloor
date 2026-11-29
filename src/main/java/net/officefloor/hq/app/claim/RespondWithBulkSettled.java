package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were settled and refused, and the settled claims. */
public class RespondWithBulkSettled {
    public void respond(@Val BulkSettled result, ObjectResponse<BulkSettled> response) {
        response.send(result);
    }
}
