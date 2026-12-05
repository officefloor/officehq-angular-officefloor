package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Reopens a closed period, making its due-total live again; only a steward may, and a period not closed is
 * refused. The reopened period goes on.
 */
public class ReopenPeriod {
    public Period reopen(@Val Period period, PeriodRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidPeriodException {
        if (!"steward".equals(settings.role(period.sheetId(), AuditLine.user(request)))) {
            throw new InvalidPeriodException("Only a steward can reopen a period.");
        }
        if (!period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is not closed.");
        }
        repository.reopen(period.id());
        return period.reopened();
    }
}
