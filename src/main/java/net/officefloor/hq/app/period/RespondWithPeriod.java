package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the changed period, as the store now holds its lock. */
public class RespondWithPeriod {
    public void respond(@PathVariable("sheetId") String sheetId, @Val PeriodResponse period, PeriodRepository periods,
            ObjectResponse<PeriodResponse> response) {
        response.send(period.withLocked(periods.locked(sheetId.trim(), period.name())));
    }
}
