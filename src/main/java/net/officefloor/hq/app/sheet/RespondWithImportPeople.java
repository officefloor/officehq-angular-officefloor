package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of an import of people. */
public class RespondWithImportPeople {
    public void respond(@Val ImportPeopleResult result, ObjectResponse<ImportPeopleResult> response) {
        response.send(result);
    }
}
