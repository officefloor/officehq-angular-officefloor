package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/** Reopen the named closed period, making its due-total live again; only the roles the permission matrix allows may (by default stewards), a period
 *  not closed, or locked, is refused. */
public class ReopenPeriod {

    public void reopen(@PathVariable("name") String name, @Val Sheet sheet, PeriodRepository periods,
            SheetRoleRepository roles, HttpServletRequest http, Out<Period> periodOut)
            throws PeriodNotFoundException, InvalidPeriodException {
        periods.lockSheet(sheet.getId());
        Period period = periods.findBySheetIdOrderByFromAsc(sheet.getId()).stream()
                .filter(p -> p.getName().equals(name.trim())).findFirst()
                .orElseThrow(() -> new PeriodNotFoundException("No such period on this sheet."));
        String role = roles.roleOf(sheet.getId(), Audit.user(http));
        if (!sheet.allows("reopen", role)) {
            throw new InvalidPeriodException("A " + role + " may not reopen a period on this sheet.");
        }
        if (!period.isClosed()) {
            throw new InvalidPeriodException("The period " + period.getName() + " is not closed.");
        }
        if (period.isLocked()) {
            throw new InvalidPeriodException("The period " + period.getName() + " is locked.");
        }
        period.reopen();
        periods.save(period);
        periodOut.set(period);
    }
}
