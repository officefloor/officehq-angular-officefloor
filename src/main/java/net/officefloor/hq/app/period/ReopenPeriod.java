package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Reopen a closed period, by a steward only: its due-total is live again (the claims dated in it
 * count at their current figures, bound ones at their bound figure). Refused when the user is not a
 * steward, or the period is missing or not closed.
 */
public class ReopenPeriod {
    public void reopen(@Val PeriodClose change, PeriodRepository periods, SettingsRepository settings, Audit audit,
            Out<Period> periodOut) throws InvalidPeriodException {
        periods.lockSheet(change.sheetId());
        if (settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD) {
            throw new InvalidPeriodException("Only a steward can reopen a period");
        }
        Period period = periods.find(change.sheetId(), change.name())
                .orElseThrow(() -> new InvalidPeriodException("No period named " + change.name() + " is on the sheet"));
        if (!period.closed() || !periods.reopen(change.sheetId(), period.name())) {
            throw new InvalidPeriodException("The period " + period.name() + " is not closed");
        }
        Period reopened = periods.find(change.sheetId(), period.name()).orElseThrow();
        audit.record("PERIOD_REOPENED sheet=" + change.sheetId() + " by=" + change.user()
                + " period=" + reopened.name());
        periodOut.set(reopened);
    }
}
