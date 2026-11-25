package net.officefloor.hq.app.sheet;

/** The delegation is refused: not by a steward, no user name, bad dates, or a to-date before the from-date. */
public class InvalidDelegationException extends Exception {
    public InvalidDelegationException(String message) {
        super(message);
    }
}
