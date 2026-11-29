package net.officefloor.hq.app.rate;

/** A rate's values, its sheet or the signed-in user are missing or not allowed. */
public class InvalidRateException extends Exception {
    private static final long serialVersionUID = 1L;

    public InvalidRateException(String message) {
        super(message);
    }
}
