package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were moved and refused, and the moved claims. */
public class RespondWithBulkReassigned {
    public void respond(@Val BulkReassigned result, ObjectResponse<BulkReassigned> response) {
        response.send(result);
    }
}
