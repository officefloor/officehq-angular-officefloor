package net.officefloor.hq.app.claim;

/** A clerk tried to settle a claim whose due is above the sheet's clerk limit. */
public class OverClerkLimitException extends Exception {
    public OverClerkLimitException(String message) {
        super(message);
    }
}
