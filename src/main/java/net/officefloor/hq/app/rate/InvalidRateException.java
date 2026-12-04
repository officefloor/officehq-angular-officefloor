package net.officefloor.hq.app.rate;

/** A rate was given for a grade other than A, B or C, or with a percent that is not valid. */
public class InvalidRateException extends Exception {
    public InvalidRateException(String message) {
        super(message);
    }
}
