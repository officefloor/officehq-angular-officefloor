package net.officefloor.hq.app.claim;

/** Who splits a claim, and the amount (more than 0.00 and less than the claim's) split off it. */
public record ClaimSplitRequest(String by, String amount) {
}
