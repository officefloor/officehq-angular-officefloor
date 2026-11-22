package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.Role;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Lock a period, by a steward only: a locked period cannot be reopened until it is unlocked. Refused when the
 * user is not a steward, or the period is missing or already locked.
 */
public class LockPeriod {
    public void lock(@Val PeriodClose change, PeriodRepository periods, SettingsRepository settings, Audit audit,
            Out<Period> periodOut) throws InvalidPeriodException {
        periodOut.set(apply(change, true, periods, settings, audit));
    }

    /** Lock ({@code lock} true) or unlock the period, auditing the change. */
    static Period apply(PeriodClose change, boolean lock, PeriodRepository periods, SettingsRepository settings,
            Audit audit) throws InvalidPeriodException {
        periods.lockSheet(change.sheetId());
        if (settings.roleOf(change.sheetId(), change.user()) != Role.STEWARD) {
            throw new InvalidPeriodException("Only a steward may " + (lock ? "lock" : "unlock") + " a period");
        }
        Period period = periods.find(change.sheetId(), change.name())
                .orElseThrow(() -> new InvalidPeriodException("No period named " + change.name() + " is on the sheet"));
        if (!periods.setLocked(change.sheetId(), period.name(), lock)) {
            throw new InvalidPeriodException("The period " + period.name() + " is "
                    + (lock ? "already locked" : "not locked"));
        }
        audit.record((lock ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED") + " sheet=" + change.sheetId()
                + " by=" + change.user() + " period=" + period.name());
        return periods.find(change.sheetId(), period.name()).orElseThrow();
    }
}
