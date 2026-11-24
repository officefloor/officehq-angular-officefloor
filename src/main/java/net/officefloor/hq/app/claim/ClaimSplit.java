package net.officefloor.hq.app.claim;

/** The result of a split: the original claim with its remaining amount, and the new claim split off it. */
public record ClaimSplit(Claim original, Claim claim) {
}
