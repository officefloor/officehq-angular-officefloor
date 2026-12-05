package net.officefloor.hq.app.opening;

/** A pasted line of opening balances names no person or period on the sheet, or gives an amount that is not valid. */
public class InvalidOpeningException extends Exception {
    public InvalidOpeningException(String message) {
        super(message);
    }
}
