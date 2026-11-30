package net.officefloor.hq.app.person;

/** A person's name is empty, or their grade is not A, B or C. */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }
}
