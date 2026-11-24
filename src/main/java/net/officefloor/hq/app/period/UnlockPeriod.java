package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Unlock the named period: stewards only, and a period not locked is refused. */
public class UnlockPeriod {

    public void unlock(@PathVariable("name") String name, @Val Sheet sheet, PeriodRepository periods,
            SheetRoleRepository roles, HttpServletRequest http, Out<Period> periodOut)
            throws PeriodNotFoundException, InvalidPeriodException {
        Period period = PeriodLocking.change(name, sheet, periods, roles, http, false);
        periodOut.set(period);
    }
}
