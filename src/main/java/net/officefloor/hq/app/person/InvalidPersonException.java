package net.officefloor.hq.app.person;

/** A person add or edit that is refused; nothing is written. */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }
}
