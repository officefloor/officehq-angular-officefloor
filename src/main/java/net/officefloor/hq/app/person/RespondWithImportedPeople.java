package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithImportedPeople {
    public void respond(@Val ImportPeopleResponse result, ObjectResponse<ImportPeopleResponse> response) {
        response.send(result);
    }
}
