package net.officefloor.hq.app.sheet;

/** A pasted opening balance is not name,period,amount for a person and a period on the sheet with an amount of two
 *  decimals, 0.00 or more. */
public class InvalidOpeningException extends Exception {
    public InvalidOpeningException(String message) {
        super(message);
    }
}
