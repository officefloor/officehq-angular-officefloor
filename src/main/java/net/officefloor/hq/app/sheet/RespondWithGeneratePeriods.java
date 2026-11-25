package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of generating periods. */
public class RespondWithGeneratePeriods {
    public void respond(@Val GeneratePeriodsResult result, ObjectResponse<GeneratePeriodsResult> response) {
        response.send(result);
    }
}
