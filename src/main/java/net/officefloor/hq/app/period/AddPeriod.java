package net.officefloor.hq.app.period;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Stores the new period. */
public class AddPeriod {
    public void add(@Val ValidPeriod request, PeriodRepository repository, Out<Period> period) {
        period.set(repository.add(request.sheetId(), request.name(), request.from(), request.to(), request.user(), request.cap()));
    }
}
