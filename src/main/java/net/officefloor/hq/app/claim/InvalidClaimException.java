package net.officefloor.hq.app.claim;

/** A claim add or edit that is refused; nothing is written. */
public class InvalidClaimException extends Exception {
    public InvalidClaimException(String message) {
        super(message);
    }
}
