package net.officefloor.hq.app.sheet;

/** The person was saved by someone else after the editor loaded it. */
public class PersonConflictException extends Exception {
    public PersonConflictException(String message) {
        super(message);
    }
}
