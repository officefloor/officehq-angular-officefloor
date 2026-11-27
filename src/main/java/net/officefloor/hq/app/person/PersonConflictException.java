package net.officefloor.hq.app.person;

/** An edit made from a version of the person that someone else has saved over since. */
public class PersonConflictException extends Exception {
    public PersonConflictException(String message) {
        super(message);
    }
}
