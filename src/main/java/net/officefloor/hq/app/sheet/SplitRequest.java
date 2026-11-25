package net.officefloor.hq.app.sheet;

/** Body of a split of a claim: the amount split off it, at most two decimals. */
public record SplitRequest(String amount) {
}
