package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Responds 200 with the period as it now stands. */
public class RespondWithPeriod {
    public void respond(@Val Period period, PeriodRepository repository, ObjectResponse<PeriodResponse> response) {
        response.send(PeriodResponse.from(period, repository.isLocked(period.id()),
                repository.claimsCount(period)));
    }
}
