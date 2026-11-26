package net.officefloor.hq.app.sheet;

/** A request on a sheet that is refused: a bad sheet id, or a field that is not valid. */
public class InvalidSheetException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidSheetException(String message) {
        super(message);
    }
}
