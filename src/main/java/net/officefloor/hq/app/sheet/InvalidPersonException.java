package net.officefloor.hq.app.sheet;

/** The person given has no name or a grade other than A, B or C. */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }
}
