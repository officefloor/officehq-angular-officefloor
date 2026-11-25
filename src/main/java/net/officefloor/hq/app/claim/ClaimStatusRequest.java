package net.officefloor.hq.app.claim;

/** The body of a claim's status change: the action (open, settle, resettle, approve, reject or void), the user,
 *  the reason for a reject, and the date (yyyy-mm-dd) a settle is made as of — blank: the sheet's today. */
public record ClaimStatusRequest(String action, String user, String reason, String on) {
}
