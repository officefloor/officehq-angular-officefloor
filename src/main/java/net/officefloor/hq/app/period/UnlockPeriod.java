package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/** Unlocks a period; only a steward may, and a period already unlocked is refused. The unlocked period goes on. */
public class UnlockPeriod {
    public Period unlock(@Val Period period, PeriodRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidPeriodException {
        if (!"steward".equals(settings.role(period.sheetId(), AuditLine.user(request)))) {
            throw new InvalidPeriodException("Only a steward may unlock a period.");
        }
        if (!period.locked()) {
            throw new InvalidPeriodException("Period " + period.name() + " is not locked.");
        }
        repository.setLocked(period.id(), false);
        return period.withLocked(false);
    }
}
