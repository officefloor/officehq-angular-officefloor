package net.officefloor.hq.app.settings;

/** A viewer tried to change something on a sheet: a viewer sees everything and may change nothing. */
public class ViewerRefusedException extends Exception {
    public ViewerRefusedException() {
        super("A viewer may not change anything on this sheet.");
    }
}
