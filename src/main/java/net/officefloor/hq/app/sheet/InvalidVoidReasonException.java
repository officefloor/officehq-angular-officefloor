package net.officefloor.hq.app.sheet;

/** The void reason given is blank, too long or already on the sheet's list. */
public class InvalidVoidReasonException extends Exception {
    public InvalidVoidReasonException(String message) {
        super(message);
    }
}
