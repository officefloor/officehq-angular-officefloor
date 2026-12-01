package net.officefloor.hq.app.note;

/** A note refused: responds 400 with the message. Nothing is written. */
public class InvalidNoteException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidNoteException(String message) {
        super(message);
    }
}
