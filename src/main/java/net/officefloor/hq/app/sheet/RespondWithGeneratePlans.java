package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Sends the result of generating the plans' claims. */
public class RespondWithGeneratePlans {
    public void respond(@Val GeneratePlansResult result, ObjectResponse<GeneratePlansResult> response) {
        response.send(result);
    }
}
