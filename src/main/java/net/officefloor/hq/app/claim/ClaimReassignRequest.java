package net.officefloor.hq.app.claim;

/** Request body to move a claim to another person: who is acting and the person (id) it goes to. */
public record ClaimReassignRequest(String user, String personId) {
}
