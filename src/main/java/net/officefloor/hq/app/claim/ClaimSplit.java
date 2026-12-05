package net.officefloor.hq.app.claim;

/** A split just made: the original claim as it now is and the new claim split off it. */
public record ClaimSplit(Claim original, Claim part) {
}
