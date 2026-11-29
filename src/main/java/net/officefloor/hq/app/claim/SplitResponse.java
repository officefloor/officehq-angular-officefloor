package net.officefloor.hq.app.claim;

/** The claim split, keeping the rest of its amount, and the new open claim split off it. */
public record SplitResponse(ClaimResponse original, ClaimResponse created) {
}
