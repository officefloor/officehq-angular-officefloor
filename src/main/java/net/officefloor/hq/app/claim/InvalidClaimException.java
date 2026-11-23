package net.officefloor.hq.app.claim;

/** A claim's amount or date is not acceptable. */
public class InvalidClaimException extends Exception {

    public InvalidClaimException(String message) {
        super(message);
    }
}
