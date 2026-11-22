package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the grade's rate and record it. */
public class ApplyRate {
    public void apply(@Val RateChange change, RateRepository repository, Audit audit, Out<Rate> rateOut) {
        repository.set(change.sheetId(), change.grade(), change.pct());
        Rate rate = repository.find(change.sheetId(), change.grade()).orElseThrow();
        audit.record("RATE_SET sheet=" + change.sheetId() + " by=" + change.user()
                + " grade=" + rate.grade() + " rate=" + rate.pct().toPlainString());
        rateOut.set(rate);
    }
}
