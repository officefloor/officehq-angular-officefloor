package net.officefloor.hq.app.claim;

/** A claim's amount, date or note is not acceptable. */
public class InvalidClaimException extends Exception {
    public InvalidClaimException(String message) {
        super(message);
    }
}
