package net.officefloor.hq.app.claim;

/** Body of a change of a claim's status: the action, one of open, settle, approve, reject, void,
 *  delete or restore,
 *  and, for reject, the reason (for void, the reason chosen from the sheet's list); for settle, the
 *  date (yyyy-MM-dd) it is settled as of (blank: now). */
public record ClaimStatusRequest(String action, String reason, String date) {
}
