package net.officefloor.hq.app.person;

/** An edit refused because the person was saved by someone else since its editor loaded it;
 *  carries the person as now stored. Nothing is written. */
public class PersonConflictException extends Exception {
    private final transient Person current;

    public PersonConflictException(Person current) {
        super("Someone else has changed this person since you opened it. The form now shows the current values.");
        this.current = current;
    }

    public Person current() {
        return current;
    }
}
