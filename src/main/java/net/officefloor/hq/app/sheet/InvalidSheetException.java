package net.officefloor.hq.app.sheet;

/** The sheet id or the signed-in user is missing or malformed. */
public class InvalidSheetException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidSheetException(String message) {
        super(message);
    }
}
