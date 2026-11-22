package net.officefloor.hq.app.rate;

import net.officefloor.hq.app.Audit;
import java.time.LocalDate;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the grade's rate for its from-date (replacing one already there) and record it. */
public class ApplyRate {
    public void apply(@Val RateChange change, RateRepository repository, SheetRepository sheets, Audit audit, Rollup rollup,
            Out<Rate> rateOut) {
        rateOut.set(set(change, repository, sheets, audit, rollup));
    }

    /** Set the rate exactly as the rate form does: store it, write RATE_SET, and record any rollup change. */
    static Rate set(RateChange change, RateRepository repository, SheetRepository sheets, Audit audit, Rollup rollup) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        // a from-date on or after the sheet's today: forward-only, it applies only to claims added from now on
        LocalDate today = sheets.find(change.sheetId()).map(Sheet::today).orElse(null);
        boolean forwardOnly = change.from() != null && today != null && !change.from().isBefore(today);
        repository.set(change.sheetId(), change.grade(), change.pct(), change.from(), change.to(), forwardOnly);
        Rate rate = repository.find(change.sheetId(), change.grade(), change.from()).orElseThrow();
        audit.record("RATE_SET sheet=" + change.sheetId() + " by=" + change.user()
                + " grade=" + rate.grade() + " rate=" + rate.pct().toPlainString()
                + (rate.from() == null ? "" : " from=" + rate.from())
                + (rate.to() == null ? "" : " to=" + rate.to()));
        rollup.record(change.sheetId(), change.user(), before);
        return rate;
    }
}
