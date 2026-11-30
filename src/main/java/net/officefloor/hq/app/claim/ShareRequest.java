package net.officefloor.hq.app.claim;

/** Body of sharing a claim: the signed-in user, the person (id) to share it with and their share percent. */
public record ShareRequest(String user, Long personId, String share) {
}
