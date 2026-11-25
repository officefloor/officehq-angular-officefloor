package net.officefloor.hq.app.sheet;

/** The signed-in user is a viewer on the sheet, so may change nothing. */
public class ViewerRefusedException extends Exception {
    public ViewerRefusedException() {
        super("A viewer may not change the sheet");
    }
}
