package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Unlock a locked period, by a steward only, so it can be reopened again. Refused when it is not locked. */
public class UnlockPeriod {
    public void unlock(@Val PeriodClose change, PeriodRepository periods, SettingsRepository settings, Audit audit,
            Out<Period> periodOut) throws InvalidPeriodException {
        periodOut.set(LockPeriod.apply(change, false, periods, settings, audit));
    }
}
