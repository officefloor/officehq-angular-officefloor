package net.officefloor.hq.app.rate;

/** The grade is not A, B or C, or the percent is not a number of 0.00 or more with two decimals. */
public class InvalidRateException extends Exception {

    public InvalidRateException(String message) {
        super(message);
    }
}
