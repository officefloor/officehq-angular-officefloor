package net.officefloor.hq.app.sheet;

/** The sheet id given is blank or too long. */
public class InvalidSheetIdException extends Exception {
    public InvalidSheetIdException(String message) {
        super(message);
    }
}
