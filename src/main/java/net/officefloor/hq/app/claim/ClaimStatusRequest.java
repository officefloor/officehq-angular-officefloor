package net.officefloor.hq.app.claim;

/** The body of a claim's status change: the action (open, settle or void) and the user. */
public record ClaimStatusRequest(String action, String user) {
}
