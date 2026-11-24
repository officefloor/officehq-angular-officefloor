package net.officefloor.hq.app.claim;

/** Body of sharing a claim: the id of the person to share it with and their share (a percent, two decimals). */
public record ShareRequest(String personId, String share) {
}
