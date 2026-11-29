package net.officefloor.hq.app.sheet;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Copies the sheet to the never-used sheet id (see {@link SheetCloner}). */
public class CloneSheet {
    public void cloneSheet(@Val ValidClone request, SheetCloner cloner, Out<CloneResponse> cloned)
            throws InvalidSheetException {
        if (!cloner.cloneTo(request.sheetId(), request.toSheetId(), request.user())) {
            throw new InvalidSheetException("Sheet " + request.toSheetId()
                    + " is already in use: a sheet can only be cloned to one never used.");
        }
        cloned.set(new CloneResponse(request.toSheetId()));
    }
}
