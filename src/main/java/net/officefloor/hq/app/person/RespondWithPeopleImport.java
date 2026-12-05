package net.officefloor.hq.app.person;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with how many people the import added. */
public class RespondWithPeopleImport {
    public void respond(@Parameter PeopleImportResponse result, ObjectResponse<PeopleImportResponse> response) {
        response.send(result);
    }
}
