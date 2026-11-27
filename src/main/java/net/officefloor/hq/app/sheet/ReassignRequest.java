package net.officefloor.hq.app.sheet;

/** The body of a claim's move to another person: the id of the person on the sheet it moves to. */
public record ReassignRequest(Long personId) {
}
