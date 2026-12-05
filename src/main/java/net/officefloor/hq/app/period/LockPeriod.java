package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/** Locks a period; only a steward may, and a period already locked is refused. The locked period goes on. */
public class LockPeriod {
    public Period lock(@Val Period period, PeriodRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidPeriodException {
        if (!"steward".equals(settings.role(period.sheetId(), AuditLine.user(request)))) {
            throw new InvalidPeriodException("Only a steward may lock a period.");
        }
        if (period.locked()) {
            throw new InvalidPeriodException("Period " + period.name() + " is already locked.");
        }
        repository.setLocked(period.id(), true);
        return period.withLocked(true);
    }
}
