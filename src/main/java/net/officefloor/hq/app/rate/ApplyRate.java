package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the grade's rate for its from-date (replacing one already there) and record it. */
public class ApplyRate {
    public void apply(@Val RateChange change, RateRepository repository, Audit audit, Rollup rollup, Out<Rate> rateOut) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        repository.set(change.sheetId(), change.grade(), change.pct(), change.from(), change.to());
        Rate rate = repository.find(change.sheetId(), change.grade(), change.from()).orElseThrow();
        audit.record("RATE_SET sheet=" + change.sheetId() + " by=" + change.user()
                + " grade=" + rate.grade() + " rate=" + rate.pct().toPlainString()
                + (rate.from() == null ? "" : " from=" + rate.from())
                + (rate.to() == null ? "" : " to=" + rate.to()));
        rollup.record(change.sheetId(), change.user(), before);
        rateOut.set(rate);
    }
}
