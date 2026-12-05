package net.officefloor.hq.app.setting;

/** A change asked for by a user the sheet makes a viewer: refused, nothing written. */
public class ViewerRefusedException extends Exception {
    private static final long serialVersionUID = 1L;

    public ViewerRefusedException(String message) {
        super(message);
    }
}
