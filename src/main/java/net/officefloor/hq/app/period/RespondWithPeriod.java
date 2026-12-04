package net.officefloor.hq.app.period;

import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.web.ObjectResponse;

/** Responds with the period as it now is. */
public class RespondWithPeriod {
    public void respond(@Parameter Period period, ObjectResponse<PeriodResponse> response) {
        response.send(PeriodResponse.from(period));
    }
}
