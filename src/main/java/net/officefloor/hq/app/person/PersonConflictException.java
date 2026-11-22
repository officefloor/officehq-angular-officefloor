package net.officefloor.hq.app.person;

/** A person change made from a version that someone else has since saved over. */
public class PersonConflictException extends Exception {
    public PersonConflictException() {
        super("Someone else saved this person in the meantime; the form now shows the current values");
    }
}
