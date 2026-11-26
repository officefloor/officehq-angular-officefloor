package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a bulk void. */
public class RespondWithBulkVoid {
    public void respond(@Val BulkVoidResult result, ObjectResponse<BulkVoidResult> response) {
        response.send(result);
    }
}
