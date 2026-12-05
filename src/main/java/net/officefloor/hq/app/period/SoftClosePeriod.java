package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Soft-closes the period, fixing each person's due-total for it, and so its own (their sum), and every pool member's
 * cut for it, as they are now, while
 * claims dated inside it can still be added and changed; refuses a period already closed or soft-closed, or a user
 * whose role may not close (the permission matrix). The soft-closed period goes on.
 */
public class SoftClosePeriod {
    public Period softClose(@Val Period period, PeriodRepository repository, Rollup rollup,
            SettingsRepository settings, HttpServletRequest request, net.officefloor.hq.app.pool.PoolFreeze freeze) throws InvalidPeriodException {
        if (!settings.allowed(period.sheetId(), AuditLine.user(request), "close")) {
            throw new InvalidPeriodException("Your role may not close a period.");
        }
        if (period.closed()) {
            throw new InvalidPeriodException("Period " + period.name()
                    + (period.soft() ? " is already soft-closed." : " is already closed."));
        }
        Map<Long, Long> personTotals = rollup.periodDueByPerson(period.sheetId(), period.from(), period.to());
        java.util.Map<Long, Long> personCarried =
                rollup.periodCarriedByPerson(period.sheetId(), period.from(), period.to());
        net.officefloor.hq.app.pool.FrozenPools pools = freeze.now(period.sheetId());
        repository.softClose(period.id(), personTotals, personCarried, pools);
        return period.softClosedWith(personTotals, personCarried, pools);
    }
}
