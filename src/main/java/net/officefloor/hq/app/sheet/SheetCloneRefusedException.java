package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.ViewerRefusedException;

/** A clone of the sheet that may not be made (not a steward, or the other sheet already used): nothing written. */
public class SheetCloneRefusedException extends ViewerRefusedException {
    private static final long serialVersionUID = 1L;

    public SheetCloneRefusedException(String message) {
        super(message);
    }
}
