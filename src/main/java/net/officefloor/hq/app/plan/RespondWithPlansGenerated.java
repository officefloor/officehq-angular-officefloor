package net.officefloor.hq.app.plan;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPlansGenerated {
    public void respond(@Val PlansGenerated generated, ObjectResponse<PlansGenerated> response) {
        response.send(generated);
    }
}
