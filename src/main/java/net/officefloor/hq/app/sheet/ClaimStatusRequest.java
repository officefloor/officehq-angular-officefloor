package net.officefloor.hq.app.sheet;

/** Body of a change of a claim's status: the action (OPEN, SETTLED, VOID, APPROVE or REJECT) and, for a
 *  reject, its reason, for a void, its void reason. */
public record ClaimStatusRequest(String status, String reason) {
}
