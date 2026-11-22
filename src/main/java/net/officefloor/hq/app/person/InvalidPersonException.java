package net.officefloor.hq.app.person;

/** A person add or change that is refused (no name, an unknown grade, no sheet). */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }
}
