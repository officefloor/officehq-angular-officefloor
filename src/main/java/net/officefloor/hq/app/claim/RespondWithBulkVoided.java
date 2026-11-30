package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were voided and refused, and the voided claims. */
public class RespondWithBulkVoided {
    public void respond(@Val BulkVoided result, ObjectResponse<BulkVoided> response) {
        response.send(result);
    }
}
