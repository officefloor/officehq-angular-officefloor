package net.officefloor.hq.app.sheet;

import net.officefloor.hq.app.setting.ViewerRefusedException;

/** A change asked of an archived sheet: refused, nothing written (handled as a viewer's refusal is). */
public class SheetArchivedException extends ViewerRefusedException {
    private static final long serialVersionUID = 1L;

    public SheetArchivedException() {
        super("This sheet is archived: nothing on it can be changed.");
    }
}
