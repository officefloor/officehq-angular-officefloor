package net.officefloor.hq.app.claim;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many claims were opened and refused, and the opened claims. */
public class RespondWithBulkOpened {
    public void respond(@Val BulkOpened result, ObjectResponse<BulkOpened> response) {
        response.send(result);
    }
}
