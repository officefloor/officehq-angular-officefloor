package net.officefloor.hq.app.claim;

/** The body of a claim's status change: the action (open, settle, resettle, approve, reject or void), the user,
 *  and the reason for a reject. */
public record ClaimStatusRequest(String action, String user, String reason) {
}
