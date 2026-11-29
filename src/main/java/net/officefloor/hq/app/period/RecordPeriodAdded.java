package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the added period in the audit file, once every rule has let it through. */
public class RecordPeriodAdded {
    public void record(@Val ValidPeriod request, @Val Period period, Audit audit) {
        audit.record("PERIOD_ADDED sheet=" + period.sheetId() + " by=" + request.user() + " period=" + period.name()
                + " from=" + period.from() + " to=" + period.to() + (period.cap() == null ? "" : " cap=" + period.cap()));
    }
}
