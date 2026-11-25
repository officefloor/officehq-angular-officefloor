package net.officefloor.hq.app.sheet;

/** No claim with the given id is kept on the sheet. */
public class ClaimNotFoundException extends Exception {
    public ClaimNotFoundException(String message) {
        super(message);
    }
}
