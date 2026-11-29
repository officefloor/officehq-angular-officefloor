package net.officefloor.hq.app.note;

/** A note, its sheet or the signed-in user are missing or not allowed. */
public class InvalidNoteException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidNoteException(String message) {
        super(message);
    }
}
