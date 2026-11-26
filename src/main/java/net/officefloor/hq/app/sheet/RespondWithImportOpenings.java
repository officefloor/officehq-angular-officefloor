package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of a paste of opening balances. */
public class RespondWithImportOpenings {
    public void respond(@Val ImportOpeningsResult result, ObjectResponse<ImportOpeningsResult> response) {
        response.send(result);
    }
}
