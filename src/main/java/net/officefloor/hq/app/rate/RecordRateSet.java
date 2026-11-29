package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the set rate in the audit file, once every rule has let it through. */
public class RecordRateSet {
    public void record(@Val ValidRate request, @Val Rate rate, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("RATE_SET sheet=" + rate.sheetId() + " by=" + request.user() + " grade=" + rate.grade()
                + " rate=" + rate.pct().toPlainString() + (rate.from() == null ? "" : " from=" + rate.from())
                + (rate.to() == null ? "" : " to=" + rate.to()));
        rollup.record(rate.sheetId(), request.user());
    }
}
