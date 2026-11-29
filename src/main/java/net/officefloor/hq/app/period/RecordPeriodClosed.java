package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the closed period and its fixed due-total in the audit file. */
public class RecordPeriodClosed {
    public void record(@Val ValidClose request, @Val Period period, Audit audit) {
        audit.record("PERIOD_CLOSED sheet=" + period.sheetId() + " by=" + request.user() + " period="
                + period.name() + " total=" + period.closedTotal().toPlainString());
    }
}
