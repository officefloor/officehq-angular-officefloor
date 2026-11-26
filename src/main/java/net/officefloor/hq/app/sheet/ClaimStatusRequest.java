package net.officefloor.hq.app.sheet;

/** Body of a change of a claim's status: the action (OPEN, SETTLED, VOID, APPROVE or REJECT) and, for a
 *  reject, its reason, for a void, its void reason; for a settle, the date (yyyy-MM-dd) to settle it as of, blank or null for none. */
public record ClaimStatusRequest(String status, String reason, String on) {
}
