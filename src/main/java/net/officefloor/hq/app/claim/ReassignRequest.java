package net.officefloor.hq.app.claim;

/** The body of a claim's move: the id of the person on the sheet it moves to. */
public record ReassignRequest(Long personId) {
}
