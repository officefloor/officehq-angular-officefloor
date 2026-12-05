package net.officefloor.hq.app.opening;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many lines the paste took. */
public class RespondWithOpeningImport {
    public void respond(@Parameter OpeningImportResponse result, ObjectResponse<OpeningImportResponse> response) {
        response.send(result);
    }
}
