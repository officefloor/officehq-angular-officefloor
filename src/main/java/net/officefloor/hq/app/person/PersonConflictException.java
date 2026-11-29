package net.officefloor.hq.app.person;

/** An edit was made from a version of the person that someone else has since changed. */
public class PersonConflictException extends Exception {
    private static final long serialVersionUID = 1L;

    static final String MESSAGE = "Someone else has changed this person since you opened it. Their values are shown; open the editor again to edit them.";

    private final PersonResponse current;

    public PersonConflictException(PersonResponse current) {
        super(MESSAGE);
        this.current = current;
    }

    public PersonResponse current() {
        return current;
    }
}
