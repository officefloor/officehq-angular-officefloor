package net.officefloor.hq.app.claim;

/** Who moves a claim, and the person on the sheet it moves to. */
public record ClaimReassignRequest(String by, Long personId) {
}
