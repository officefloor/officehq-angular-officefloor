package net.officefloor.hq.app.claim;

/** Body of reminding a claim: the signed-in user. */
public record RemindRequest(String user) {
}
