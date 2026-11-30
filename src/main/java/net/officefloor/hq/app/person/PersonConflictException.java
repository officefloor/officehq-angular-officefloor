package net.officefloor.hq.app.person;

/** The person was saved by someone else after the editor loaded it; carries the person as stored now. */
public class PersonConflictException extends Exception {
    private final PersonResponse current;

    public PersonConflictException(PersonResponse current) {
        super("Someone else saved this person since you opened it. The form now shows their changes.");
        this.current = current;
    }

    public PersonResponse current() {
        return current;
    }
}
