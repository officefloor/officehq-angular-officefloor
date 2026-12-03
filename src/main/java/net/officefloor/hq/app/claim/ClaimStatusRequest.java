package net.officefloor.hq.app.claim;

/** Body of a claim's status change: the action to take (open, settle or void). */
public record ClaimStatusRequest(String action) {
}
