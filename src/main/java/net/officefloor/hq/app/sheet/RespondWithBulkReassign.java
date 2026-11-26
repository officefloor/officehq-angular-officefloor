package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk reassign. */
public class RespondWithBulkReassign {
    public void respond(@Val BulkReassignResult result, ObjectResponse<BulkReassignResult> response) {
        response.send(result);
    }
}
