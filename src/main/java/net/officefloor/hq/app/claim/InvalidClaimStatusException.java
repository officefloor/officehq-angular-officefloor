package net.officefloor.hq.app.claim;

/** A status change the claim's status does not allow. */
public class InvalidClaimStatusException extends Exception {
    public InvalidClaimStatusException(String message) {
        super(message);
    }
}
