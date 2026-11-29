package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the reopened period in the audit file. */
public class RecordPeriodReopened {
    public void record(@Val ValidReopen request, @Val Period period, Audit audit) {
        audit.record("PERIOD_REOPENED sheet=" + period.sheetId() + " by=" + request.user() + " period="
                + period.name());
    }
}
