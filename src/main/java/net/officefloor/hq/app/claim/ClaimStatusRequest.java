package net.officefloor.hq.app.claim;

/** Who changes a claim's status, and how: open, settle, void, approve or reject (with a reason);
 * a settle may carry the date it is settled as of (blank: the sheet's today). */
public record ClaimStatusRequest(String by, String action, String reason, String on) {
}
