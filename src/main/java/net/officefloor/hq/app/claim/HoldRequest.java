package net.officefloor.hq.app.claim;

/** Body of holding or releasing a claim: the signed-in user. */
public record HoldRequest(String user) {
}
