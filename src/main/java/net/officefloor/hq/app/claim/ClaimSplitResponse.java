package net.officefloor.hq.app.claim;

/** The claims of a split: the original as it now stands, and the new claim split off it. */
public record ClaimSplitResponse(ClaimResponse original, ClaimResponse created) {
}
