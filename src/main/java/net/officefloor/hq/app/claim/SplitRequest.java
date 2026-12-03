package net.officefloor.hq.app.claim;

/** The body of a claim's split: the amount (two decimals at most) to split off it. */
public record SplitRequest(String amount) {
}
