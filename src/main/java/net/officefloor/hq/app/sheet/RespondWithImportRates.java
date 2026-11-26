package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of an import of rates. */
public class RespondWithImportRates {
    public void respond(@Val ImportRatesResult result, ObjectResponse<ImportRatesResult> response) {
        response.send(result);
    }
}
