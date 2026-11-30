package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/** Records the withdrawn rate in the audit file, then the rollup it moved. */
public class RecordRateWithdrawn {
    public void record(@Val ValidRateWithdraw request, Audit audit, Rollup rollup) {
        audit.record("RATE_WITHDRAWN sheet=" + request.sheetId() + " by=" + request.user() + " grade=" + request.grade()
                + (request.from() == null ? "" : " from=" + request.from()));
        rollup.record(request.sheetId(), request.user());
        rollup.followSource(request.sheetId());
    }
}
