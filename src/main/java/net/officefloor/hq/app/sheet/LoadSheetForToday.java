package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Val;

/** The sheet must already exist (it is on screen) before its today can change. */
public class LoadSheetForToday {
    public void load(@Val SheetToday change, SheetRepository repository) throws InvalidSheetRequestException {
        if (repository.find(change.sheetId()).isEmpty()) {
            throw new InvalidSheetRequestException("Load the sheet first");
        }
    }
}
