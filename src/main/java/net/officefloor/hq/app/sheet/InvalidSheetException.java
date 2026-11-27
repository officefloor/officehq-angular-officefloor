package net.officefloor.hq.app.sheet;

/** A sheet id or user name that cannot be used. */
public class InvalidSheetException extends Exception {
    public InvalidSheetException(String message) {
        super(message);
    }
}
