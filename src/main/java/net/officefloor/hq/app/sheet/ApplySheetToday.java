package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Store the sheet's new today and publish the sheet as it now is. */
public class ApplySheetToday {
    public void apply(@Val SheetToday change, SheetRepository repository, Out<Sheet> sheetOut) {
        repository.setToday(change.sheetId(), change.today());
        sheetOut.set(repository.find(change.sheetId()).orElseThrow());
    }
}
