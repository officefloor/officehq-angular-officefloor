package net.officefloor.hq.app.claim;

/** A person holding a share of a claim: their id and their share percent with two decimals. */
public record ClaimShare(long personId, String share) {
}
