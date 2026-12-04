package net.officefloor.hq.app.person;

/** The person was saved by someone else since the editor loaded it. */
public class PersonConflictException extends Exception {
    public PersonConflictException(String message) {
        super(message);
    }
}
