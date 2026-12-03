package net.officefloor.hq.app.statement;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithGradeDueTotals {
    public void respond(@Val GradeDueTotalsResponse result, ObjectResponse<GradeDueTotalsResponse> response) {
        response.send(result);
    }
}
