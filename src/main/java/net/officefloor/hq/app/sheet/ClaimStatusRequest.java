package net.officefloor.hq.app.sheet;

/** Body of a change of a claim's status: the status to move to (OPEN, SETTLED or VOID). */
public record ClaimStatusRequest(String status) {
}
