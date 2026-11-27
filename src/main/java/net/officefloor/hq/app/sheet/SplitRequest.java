package net.officefloor.hq.app.sheet;

/** The body of a claim's split: the amount to split off (more than 0.00 and less than the claim's amount). */
public record SplitRequest(String amount) {
}
