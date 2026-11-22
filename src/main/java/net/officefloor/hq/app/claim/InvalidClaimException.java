package net.officefloor.hq.app.claim;

/** A claim add or change that is refused (a bad amount or date, no sheet, nobody signed in). */
public class InvalidClaimException extends Exception {
    public InvalidClaimException(String message) {
        super(message);
    }
}
