package net.officefloor.hq.app.sheet;

/**
 * The body of a claim status change: the action, one of open, settle, void, approve or reject, and for a
 * reject the reason.
 */
public record ClaimStatusRequest(String action, String reason) {
}
