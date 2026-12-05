package net.officefloor.hq.app.rate;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many rates the import set. */
public class RespondWithRateImport {
    public void respond(@Parameter RateImportResponse result, ObjectResponse<RateImportResponse> response) {
        response.send(result);
    }
}
