package net.officefloor.hq.app.voidreason;

/** A void reason, its sheet or the signed-in user are missing or not allowed. */
public class InvalidVoidReasonException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidVoidReasonException(String message) {
        super(message);
    }
}
