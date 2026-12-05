package net.officefloor.hq.app.person;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people a bulk retire retired. */
public class RespondWithBulkRetire {
    public void respond(@Parameter BulkRetireResponse result, ObjectResponse<BulkRetireResponse> response) {
        response.send(result);
    }
}
