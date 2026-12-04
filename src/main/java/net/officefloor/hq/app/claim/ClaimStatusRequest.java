package net.officefloor.hq.app.claim;

/**
 * Body of a claim's status change: the action to take (open, settle, void, approve or reject), a reject's
 * reason, and the date a settle is made as of (blank: the sheet's today).
 */
public record ClaimStatusRequest(String action, String reason, String on) {
}
