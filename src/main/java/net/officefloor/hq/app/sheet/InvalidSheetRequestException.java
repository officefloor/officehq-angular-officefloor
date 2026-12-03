package net.officefloor.hq.app.sheet;

/** A sheet request the app refuses; answered 400 with the message. */
public class InvalidSheetRequestException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidSheetRequestException(String message) {
        super(message);
    }
}
