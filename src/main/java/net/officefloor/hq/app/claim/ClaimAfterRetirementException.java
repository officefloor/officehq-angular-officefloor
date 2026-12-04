package net.officefloor.hq.app.claim;

/** A claim dated after its person's retirement date cannot be added, or edited onto such a date. */
public class ClaimAfterRetirementException extends Exception {
    public ClaimAfterRetirementException(String message) {
        super(message);
    }
}
