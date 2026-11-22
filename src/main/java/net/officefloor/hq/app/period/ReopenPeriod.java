package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Reopen a closed or soft-closed period, by a steward only: its due-total is live again (the claims dated in it
 * count at their current figures, bound ones at their bound figure). Refused when the user is not a
 * steward, or the period is missing, locked or not closed.
 */
public class ReopenPeriod {
    public void reopen(@Val PeriodClose change, PeriodRepository periods, SettingsRepository settings, Audit audit,
            Out<Period> periodOut) throws InvalidPeriodException {
        periods.lockSheet(change.sheetId());
        if (!settings.permits(change.sheetId(), "reopen", change.user())) {
            throw new InvalidPeriodException("Your role may not reopen a period on this sheet");
        }
        Period period = periods.find(change.sheetId(), change.name())
                .orElseThrow(() -> new InvalidPeriodException("No period named " + change.name() + " is on the sheet"));
        if (period.locked()) {
            throw new InvalidPeriodException("The period " + period.name() + " is locked; unlock it first");
        }
        if (!period.fixed() || !periods.reopen(change.sheetId(), period.name())) {
            throw new InvalidPeriodException("The period " + period.name() + " is not closed");
        }
        Period reopened = periods.find(change.sheetId(), period.name()).orElseThrow();
        audit.record("PERIOD_REOPENED sheet=" + change.sheetId() + " by=" + change.user()
                + " period=" + reopened.name());
        periodOut.set(reopened);
    }
}
