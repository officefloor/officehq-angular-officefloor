package net.officefloor.hq.app.claim;

/** Body of deferring a claim: the signed-in user and the date, yyyy-mm-dd, to defer it until. */
public record DeferRequest(String user, String until) {
}
