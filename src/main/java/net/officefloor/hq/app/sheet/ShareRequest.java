package net.officefloor.hq.app.sheet;

/** Body of sharing a claim: the id of the person given the share and the share percent. */
public record ShareRequest(Long personId, String share) {
}
