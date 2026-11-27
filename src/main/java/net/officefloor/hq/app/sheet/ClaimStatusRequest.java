package net.officefloor.hq.app.sheet;

/**
 * The body of a claim status change: the action, one of open, settle, void, approve, reject, resettle, delete or restore, and for a
 * reject the reason.
 */
public record ClaimStatusRequest(String action, String reason) {
}
