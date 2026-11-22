package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.period.PeriodCloser;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the sheet's new today, close the periods past their grace days, and publish the sheet as it now is. */
public class ApplySheetToday {
    public void apply(@Val SheetToday change, SheetRepository repository, Rollup rollup, PeriodCloser closer,
            Out<Sheet> sheetOut) {
        Rollup.Snapshot before = rollup.snapshot(change.sheetId());
        repository.setToday(change.sheetId(), change.today());
        closer.autoClose(change.sheetId(), change.user(), change.today());
        rollup.record(change.sheetId(), change.user(), before);
        sheetOut.set(repository.find(change.sheetId()).orElseThrow());
    }
}
