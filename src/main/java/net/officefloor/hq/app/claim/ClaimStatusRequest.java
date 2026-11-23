package net.officefloor.hq.app.claim;

/** Body of a change of a claim's status: the action, one of open, settle or void. */
public record ClaimStatusRequest(String action) {
}
