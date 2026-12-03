package net.officefloor.hq.app.claim;

/** Body of a claim's status change: the action to take (open, settle, void, approve or reject) and a reject's reason. */
public record ClaimStatusRequest(String action, String reason) {
}
