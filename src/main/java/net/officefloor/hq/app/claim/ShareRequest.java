package net.officefloor.hq.app.claim;

/** The body of a claim's share: the person it is shared with (their id) and the share percent (two decimals). */
public record ShareRequest(String personId, String share) {
}
