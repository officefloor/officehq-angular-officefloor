package net.officefloor.hq.app.settings;

/** A change was refused for who made it or because the sheet is archived; e.g. a viewer tried to change something on a sheet: a viewer sees everything and may change nothing. */
public class ViewerRefusedException extends Exception {
    public ViewerRefusedException() {
        super("A viewer may not change anything on this sheet.");
    }

    public ViewerRefusedException(String message) {
        super(message);
    }
}
