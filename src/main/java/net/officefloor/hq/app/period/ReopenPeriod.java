package net.officefloor.hq.app.period;

import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.AuditLine;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Val;

/**
 * Reopens a closed period, making its due-total live again; only a role the permission matrix allows to reopen (a steward by default) may, and a period not closed is
 * refused. The reopened period goes on.
 */
public class ReopenPeriod {
    public Period reopen(@Val Period period, PeriodRepository repository, SettingsRepository settings,
            HttpServletRequest request) throws InvalidPeriodException {
        if (!settings.allowed(period.sheetId(), AuditLine.user(request), "reopen")) {
            throw new InvalidPeriodException("Your role may not reopen a period.");
        }
        if (period.locked()) {
            throw new InvalidPeriodException("Period " + period.name() + " is locked.");
        }
        if (!period.closed()) {
            throw new InvalidPeriodException("Period " + period.name() + " is not closed.");
        }
        repository.reopen(period.id());
        return period.reopened();
    }
}
