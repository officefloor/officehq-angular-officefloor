package net.officefloor.hq.app.person;

/** A person's values, its sheet or the signed-in user are missing or not allowed. */
public class InvalidPersonException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidPersonException(String message) {
        super(message);
    }
}
