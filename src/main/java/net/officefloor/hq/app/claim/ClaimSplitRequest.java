package net.officefloor.hq.app.claim;

/** The body of a claim's split: the amount (two decimals) split off it, and the user. */
public record ClaimSplitRequest(String amount, String user) {
}
