package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;

/** Records the set rate in the audit file, once every rule has let it through. */
public class RecordRateSet {
    public void record(@Val ValidRate request, @Val Rate rate, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        write(request.user(), rate, audit, rollup);
    }

    /** Writes the RATE_SET record for a rate set by the user, then the rollup it moved (and the figures of the clones that follow it). */
    static void write(String user, Rate rate, Audit audit, net.officefloor.hq.app.Rollup rollup) {
        audit.record("RATE_SET sheet=" + rate.sheetId() + " by=" + user + " grade=" + rate.grade()
                + " rate=" + rate.pct().toPlainString() + (rate.from() == null ? "" : " from=" + rate.from())
                + (rate.to() == null ? "" : " to=" + rate.to()));
        rollup.record(rate.sheetId(), user);
        rollup.followSource(rate.sheetId());
    }
}
