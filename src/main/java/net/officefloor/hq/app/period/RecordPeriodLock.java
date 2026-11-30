package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the locked or unlocked period in the audit file. */
public class RecordPeriodLock {
    public void record(@Val ValidLock request, @Val Period period, Audit audit) {
        audit.record((request.lock() ? "PERIOD_LOCKED" : "PERIOD_UNLOCKED") + " sheet=" + period.sheetId() + " by="
                + request.user() + " period=" + period.name());
    }
}
