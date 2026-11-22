package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPeriodsGenerated {
    public void respond(@Val PeriodGenerated generated, ObjectResponse<PeriodGenerated> response) {
        response.send(generated);
    }
}
