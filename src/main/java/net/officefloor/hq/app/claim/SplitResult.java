package net.officefloor.hq.app.claim;

/** The answer to a split: the claim split (with the rest of its amount) and the new claim split off it. */
public record SplitResult(Claim claim, Claim split) {
}
