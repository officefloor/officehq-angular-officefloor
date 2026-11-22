package net.officefloor.hq.app.rate;

/** A rate setting that is refused (no sheet, an unknown grade, not a percent with two decimals). */
public class InvalidRateException extends Exception {
    public InvalidRateException(String message) {
        super(message);
    }
}
