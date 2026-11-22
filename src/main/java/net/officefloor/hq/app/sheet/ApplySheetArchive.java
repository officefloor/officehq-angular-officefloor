package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Archive the sheet, record it, and publish the sheet as it now is. */
public class ApplySheetArchive {
    public void apply(@Val SheetArchive change, SheetRepository repository, Audit audit, Out<Sheet> sheetOut)
            throws InvalidSheetRequestException {
        if (!repository.archive(change.sheetId())) {
            throw new InvalidSheetRequestException("The sheet is already archived");
        }
        audit.record("SHEET_ARCHIVED sheet=" + change.sheetId() + " by=" + change.user());
        sheetOut.set(repository.find(change.sheetId()).orElseThrow());
    }
}
