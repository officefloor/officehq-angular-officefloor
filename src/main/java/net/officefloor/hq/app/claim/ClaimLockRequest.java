package net.officefloor.hq.app.claim;

/** Request body to lock or release a claim's editor: who is acting. */
public record ClaimLockRequest(String user) {
}
