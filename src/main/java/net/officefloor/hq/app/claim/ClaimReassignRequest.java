package net.officefloor.hq.app.claim;

/** The body of a claim's move to another person: the id of the person it moves to, and the user. */
public record ClaimReassignRequest(Long personId, String user) {
}
