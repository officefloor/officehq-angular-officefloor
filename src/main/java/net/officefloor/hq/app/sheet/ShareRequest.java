package net.officefloor.hq.app.sheet;

/** The body of sharing a claim: the person (by id) to share it with and their share percent. */
public record ShareRequest(Long personId, String share) {
}
