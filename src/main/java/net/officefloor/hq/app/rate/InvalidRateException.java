package net.officefloor.hq.app.rate;

/** The grade is not A, B or C, or the rate is not a percent from 0.00 to 100.00. */
public class InvalidRateException extends Exception {
    public InvalidRateException(String message) {
        super(message);
    }
}
