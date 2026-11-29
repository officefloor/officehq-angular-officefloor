package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds with how many rates the import set. */
public class RespondWithImportedRates {
    public void respond(@Val ImportedRates imported, ObjectResponse<ImportedRates> response) {
        response.send(imported);
    }
}
