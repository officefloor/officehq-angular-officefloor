package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/**
 * Withdraw the newest version of a grade's rate for its from-date: the version before it applies again, or with none
 * the rate is gone. Writes RATE_WITHDRAWN and records any rollup change.
 */
public class WithdrawRate {
    public void withdraw(@Val RateWithdrawal change, RateRepository repository, Audit audit, Rollup rollup,
            ObjectResponse<RateWithdrawResponse> response) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        repository.withdraw(change.sheetId(), change.grade(), change.from());
        audit.record("RATE_WITHDRAWN sheet=" + change.sheetId() + " by=" + change.user()
                + " grade=" + change.grade()
                + (change.from() == null ? "" : " from=" + change.from()));
        rollup.record(change.sheetId(), change.user(), before);
        response.send(new RateWithdrawResponse(change.grade(), change.from() == null ? null : change.from().toString()));
    }
}
