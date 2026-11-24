package net.officefloor.hq.app.claim;

/** The body of a claim editor's lock or release: the user. */
public record ClaimLockRequest(String user) {
}
