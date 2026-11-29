package net.officefloor.hq.app.claim;

/** A claim's values, its person, its sheet or the signed-in user are missing or not allowed. */
public class InvalidClaimException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidClaimException(String message) {
        super(message);
    }
}
