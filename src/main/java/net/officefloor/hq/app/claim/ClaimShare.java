package net.officefloor.hq.app.claim;

/** A share of a claim held by another person on the sheet: the holder's id, their name and the share percent (two decimals). */
public record ClaimShare(long personId, String name, String share) {
}
