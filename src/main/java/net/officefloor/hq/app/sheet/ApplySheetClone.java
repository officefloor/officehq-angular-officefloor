package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Clone the sheet to the new id, and record it: SHEET_CLONE_MADE on this sheet; SHEET_CLONED on the clone, followed
 * by its ROLLUP line for every person and its TOTALS.
 */
public class ApplySheetClone {
    public void apply(@Val SheetClone change, SheetCloner cloner, Audit audit, Rollup rollup,
            Out<SheetCloneResponse> out) throws InvalidSheetRequestException {
        if (!cloner.cloneSheet(change.sheetId(), change.toSheetId(), change.user())) {
            throw new InvalidSheetRequestException(
                    "The sheet " + change.toSheetId() + " is already in use: clone to a new sheet id");
        }
        audit.record("SHEET_CLONE_MADE sheet=" + change.sheetId() + " by=" + change.user() + " to=" + change.toSheetId());
        audit.record("SHEET_CLONED sheet=" + change.toSheetId() + " by=" + change.user() + " from=" + change.sheetId());
        rollup.recordAll(change.toSheetId(), change.user());
        out.set(new SheetCloneResponse(change.sheetId(), change.toSheetId()));
    }
}
