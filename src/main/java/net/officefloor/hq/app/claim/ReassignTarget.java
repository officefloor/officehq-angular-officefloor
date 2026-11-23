package net.officefloor.hq.app.claim;

/** The id of the person a claim is to move to, as bound from the request. */
public record ReassignTarget(long personId) {
}
