package net.officefloor.hq.app.claim;

/** A holder of a share of a claim: the person (on the claim's sheet) and their share percent (two decimals). */
public record ClaimShare(long personId, String share) {
}
