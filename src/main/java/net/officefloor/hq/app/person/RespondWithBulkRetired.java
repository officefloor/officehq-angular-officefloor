package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithBulkRetired {
    public void respond(@Val BulkRetireResponse result, ObjectResponse<BulkRetireResponse> response) {
        response.send(result);
    }
}
