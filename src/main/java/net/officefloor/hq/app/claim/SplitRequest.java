package net.officefloor.hq.app.claim;

/** Body of splitting a claim: the signed-in user and the amount to split off. */
public record SplitRequest(String user, String amount) {
}
