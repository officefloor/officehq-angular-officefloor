package net.officefloor.hq.app.person;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithImportPeople {
    public void respond(@Val ImportedPeople imported, ObjectResponse<ImportedPeople> response) {
        response.send(imported);
    }
}
