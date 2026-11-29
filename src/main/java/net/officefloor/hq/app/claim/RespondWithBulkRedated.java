package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were re-dated and refused, and the re-dated claims. */
public class RespondWithBulkRedated {
    public void respond(@Val BulkRedated result, ObjectResponse<BulkRedated> response) {
        response.send(result);
    }
}
