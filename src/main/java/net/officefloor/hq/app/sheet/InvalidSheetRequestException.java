package net.officefloor.hq.app.sheet;

/** A sheet request missing its id or its user. */
public class InvalidSheetRequestException extends Exception {
    public InvalidSheetRequestException(String message) {
        super(message);
    }
}
