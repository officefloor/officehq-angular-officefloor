package net.officefloor.hq.app.rate;

/** A rate set that is refused; nothing is written. */
public class InvalidRateException extends Exception {
    public InvalidRateException(String message) {
        super(message);
    }
}
