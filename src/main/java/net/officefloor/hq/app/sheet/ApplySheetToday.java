package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.period.PeriodCloser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the sheet's new today, release every claim editor's lock, close the periods past their grace days, and publish the sheet as it now is. */
public class ApplySheetToday {
    public void apply(@Val SheetToday change, SheetRepository repository, Rollup rollup, PeriodCloser closer, ClaimRepository claims,
            SheetHistory history, Out<Sheet> sheetOut) {
        history.capture(change.sheetId()); // every change so far was made under the today that is ending
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        repository.setToday(change.sheetId(), change.today());
        claims.unlockAll(change.sheetId()); // a today change releases every claim editor's lock
        closer.autoClose(change.sheetId(), change.user(), change.today());
        rollup.record(change.sheetId(), change.user(), before);
        sheetOut.set(repository.find(change.sheetId()).orElseThrow());
    }
}
