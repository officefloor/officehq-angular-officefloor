package net.officefloor.hq.app.claim;

/** Body of a status change of a claim: the signed-in user and the action (open, settle or void). */
public record StatusChangeRequest(String user, String action) {
}
