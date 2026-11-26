package net.officefloor.hq.app.sheet;

/** A sheet id that is blank or too long. */
public class InvalidSheetException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidSheetException(String message) {
        super(message);
    }
}
