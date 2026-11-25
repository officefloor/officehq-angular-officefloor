package net.officefloor.hq.app.sheet;

/** The sheet is archived, so nothing on it may be changed. */
public class SheetArchivedException extends Exception {
    public SheetArchivedException() {
        super("The sheet is archived and may not be changed");
    }
}
