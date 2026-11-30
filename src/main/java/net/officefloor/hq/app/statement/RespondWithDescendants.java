package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithDescendants {
    public void respond(@Val DescendantsResponse figures, ObjectResponse<DescendantsResponse> response) {
        response.send(figures);
    }
}
