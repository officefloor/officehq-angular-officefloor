package net.officefloor.hq.app.claim;

/** A validated reassignment: who asks for it and the person the claim moves to. */
public record ClaimReassign(String user, long personId, boolean bulk) {
}
