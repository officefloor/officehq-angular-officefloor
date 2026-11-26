package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk hold. */
public class RespondWithBulkHold {
    public void respond(@Val BulkHoldResult result, ObjectResponse<BulkHoldResult> response) {
        response.send(result);
    }
}
