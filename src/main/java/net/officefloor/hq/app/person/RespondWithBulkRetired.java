package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people were retired, and those people. */
public class RespondWithBulkRetired {
    public void respond(@Val BulkRetired result, ObjectResponse<BulkRetired> response) {
        response.send(result);
    }
}
