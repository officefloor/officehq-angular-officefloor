package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.settings.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetNotFoundException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Lock a period, by a steward only: a locked period cannot be reopened. A locked period is refused. */
public class LockPeriod {
    public void lock(@PathVariable("sheetId") String sheetId, @PathVariable("name") String name,
            @Val PeriodCloseRequest request, SheetRepository sheets, PeriodRepository periods,
            SettingsRepository settings, Audit audit, Out<PeriodResponse> period)
            throws SheetNotFoundException, InvalidPeriodException {
        period.set(PeriodLocking.set(sheetId, name, request.user(), true, sheets, periods, settings, audit));
    }
}
