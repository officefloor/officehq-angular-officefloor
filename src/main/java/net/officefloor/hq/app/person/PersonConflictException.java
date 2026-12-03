package net.officefloor.hq.app.person;

/** An edit of a person loaded at a version someone else has since saved over. */
public class PersonConflictException extends Exception {
    private static final long serialVersionUID = 1L;

    private final transient Person current;

    public PersonConflictException(Person current) {
        super("Someone else has changed this person since you opened it. The form now shows their values.");
        this.current = current;
    }

    /** The person as stored now. */
    public Person current() {
        return current;
    }
}
