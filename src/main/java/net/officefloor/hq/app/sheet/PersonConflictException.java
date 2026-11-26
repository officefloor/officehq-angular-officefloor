package net.officefloor.hq.app.sheet;

/** An edit of a person refused because someone else saved the person after the editor loaded them. */
public class PersonConflictException extends InvalidSheetException {
    private static final long serialVersionUID = 1L;

    public PersonConflictException() {
        super("Someone else saved this person since you opened the editor. The form now shows their values.");
    }
}
