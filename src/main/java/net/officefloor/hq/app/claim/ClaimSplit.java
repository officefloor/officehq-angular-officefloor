package net.officefloor.hq.app.claim;

/** The result of a split: the original claim (with the rest of its amount) and the new claim split off it. */
public record ClaimSplit(Claim original, Claim created) {
}
