package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk retire. */
public class RespondWithBulkRetire {
    public void respond(@Val BulkRetireResult result, ObjectResponse<BulkRetireResult> response) {
        response.send(result);
    }
}
