package net.officefloor.hq.app.sheet;

/**
 * The body of a claim status change: the action, one of open, settle, void, approve, reject, resettle, delete or restore, and for a
 * reject the reason; for a settle, the date it is settled as of (yyyy-mm-dd; blank = as it stands).
 */
public record ClaimStatusRequest(String action, String reason, String on) {
}
