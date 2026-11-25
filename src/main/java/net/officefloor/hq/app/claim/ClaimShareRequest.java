package net.officefloor.hq.app.claim;

/** The body of sharing a claim: the user, the holder's person id and the share (a percent, two decimals). */
public record ClaimShareRequest(String user, String personId, String share) {
}
