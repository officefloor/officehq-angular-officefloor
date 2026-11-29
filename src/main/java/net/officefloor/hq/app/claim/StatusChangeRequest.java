package net.officefloor.hq.app.claim;

/** Body of a status change of a claim: the signed-in user and the action (open, settle, void, approve or reject),
 * and the reason given for a rejection. */
public record StatusChangeRequest(String user, String action, String reason) {
}
