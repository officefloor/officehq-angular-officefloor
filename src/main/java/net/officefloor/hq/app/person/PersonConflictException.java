package net.officefloor.hq.app.person;

/** The person was saved by someone else since the editor loaded them. */
public class PersonConflictException extends Exception {

    public PersonConflictException(String message) {
        super(message);
    }
}
