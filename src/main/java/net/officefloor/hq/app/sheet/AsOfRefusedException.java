package net.officefloor.hq.app.sheet;

/** The signed-in user's screen shows the sheet as of a date, so nothing may be changed from it. */
public class AsOfRefusedException extends Exception {
    public AsOfRefusedException() {
        super("The sheet is shown as of a date: clear the as-of date to change it");
    }
}
