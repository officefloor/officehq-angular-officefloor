package net.officefloor.hq.app.note;

/** A note with a blank or too long text. */
public class InvalidNoteException extends Exception {
    public InvalidNoteException(String message) {
        super(message);
    }
}
