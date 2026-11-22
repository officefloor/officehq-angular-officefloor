package net.officefloor.hq.app.person;

/** A person add or change that is refused (no name, a name already on the sheet, an unknown grade, no sheet). */
public class InvalidPersonException extends Exception {
    public InvalidPersonException(String message) {
        super(message);
    }
}
