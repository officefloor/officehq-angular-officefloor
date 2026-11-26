package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk re-date. */
public class RespondWithBulkRedate {
    public void respond(@Val BulkRedateResult result, ObjectResponse<BulkRedateResult> response) {
        response.send(result);
    }
}
