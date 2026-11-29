package net.officefloor.hq.app.claim;

/** Body of re-dating a claim: the signed-in user and the claim's new date, yyyy-mm-dd. */
public record RedateRequest(String user, String date) {
}
