package net.officefloor.hq.app.sheet;

/** The claim given has a missing or invalid amount, an invalid date or too long a note. */
public class InvalidClaimException extends Exception {
    public InvalidClaimException(String message) {
        super(message);
    }
}
