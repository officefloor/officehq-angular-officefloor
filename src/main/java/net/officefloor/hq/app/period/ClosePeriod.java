package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Closes the period, fixing each person's due-total for it, and so its own (their sum), as they are now (later rate changes do not alter it),
 * and every pool member's cut for it as it stands now; a soft-closed period is closed
 * with its figures fixed afresh; refuses a period already closed, or a user whose role may not close (the permission matrix). The closed period goes on.
 */
public class ClosePeriod {
    public Period close(@Val Period period, PeriodRepository repository, Rollup rollup, SettingsRepository settings,
            HttpServletRequest request, net.officefloor.hq.app.pool.PoolFreeze freeze) throws InvalidPeriodException {
        if (!settings.allowed(period.sheetId(), AuditLine.user(request), "close")) {
            throw new InvalidPeriodException("Your role may not close a period.");
        }
        if (period.hardClosed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already closed.");
        }
        java.util.Map<Long, Long> personTotals =
                rollup.periodDueByPerson(period.sheetId(), period.from(), period.to());
        java.util.Map<Long, Long> personCarried =
                rollup.periodCarriedByPerson(period.sheetId(), period.from(), period.to());
        net.officefloor.hq.app.pool.FrozenPools pools = freeze.now(period.sheetId());
        repository.close(period.id(), personTotals, personCarried, pools);
        return period.closedWith(personTotals, personCarried, pools);
    }
}
