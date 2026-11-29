package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.plugin.variable.Val;

/**
 * Records the clone once every rule has let it through: SHEET_CLONE_MADE on this sheet, and on the clone
 * SHEET_CLONED followed by the figures of every person on it and its totals.
 */
public class RecordSheetCloned {
    public void record(@Val ValidClone request, Audit audit, Rollup rollup) {
        audit.record("SHEET_CLONE_MADE sheet=" + request.sheetId() + " by=" + request.user() + " to=" + request.toSheetId());
        audit.record("SHEET_CLONED sheet=" + request.toSheetId() + " by=" + request.user() + " from=" + request.sheetId());
        rollup.recordAll(request.toSheetId(), request.user());
    }
}
