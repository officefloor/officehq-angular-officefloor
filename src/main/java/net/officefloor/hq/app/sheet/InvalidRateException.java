package net.officefloor.hq.app.sheet;

/** The rate given has a grade other than A, B or C, or is not a percent from 0 to 100 with at most two decimals. */
public class InvalidRateException extends Exception {
    public InvalidRateException(String message) {
        super(message);
    }
}
