package net.officefloor.hq.app.claim;

/** A claim's amount or date is not valid. */
public class InvalidClaimException extends Exception {
    public InvalidClaimException(String message) {
        super(message);
    }
}
