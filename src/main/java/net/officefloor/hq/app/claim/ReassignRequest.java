package net.officefloor.hq.app.claim;

/** Body of a move of a claim to another person: the signed-in user and the person the claim moves to. */
public record ReassignRequest(String user, Long personId) {
}
