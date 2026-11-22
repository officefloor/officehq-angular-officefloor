package net.officefloor.hq.app.period;

import java.util.Map;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithPeriod {
    public void respond(@Val Period period, PeriodRepository periods, ObjectResponse<PeriodResponse> response) {
        response.send(PeriodResponse.from(period, periods.openings(period.sheetId()).getOrDefault(period.name(), Map.of()),
                periods.poolCuts(period.sheetId()).getOrDefault(period.name(), Map.of())));
    }
}
