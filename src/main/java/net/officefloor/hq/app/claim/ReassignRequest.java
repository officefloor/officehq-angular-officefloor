package net.officefloor.hq.app.claim;

/** Body of a move of a claim to another person: the id of the person it moves to. */
public record ReassignRequest(String toPersonId) {
}
