package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Lock the named period so it cannot be reopened: stewards only, and a period already locked is refused. */
public class LockPeriod {

    public void lock(@PathVariable("name") String name, @Val Sheet sheet, PeriodRepository periods,
            SheetRoleRepository roles, HttpServletRequest http, Out<Period> periodOut)
            throws PeriodNotFoundException, InvalidPeriodException {
        Period period = PeriodLocking.change(name, sheet, periods, roles, http, true);
        periodOut.set(period);
    }
}
