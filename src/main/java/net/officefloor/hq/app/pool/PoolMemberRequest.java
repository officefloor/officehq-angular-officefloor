package net.officefloor.hq.app.pool;

/** Add a member to a pool: the person's id, their share percent, by the signed-in user. */
public record PoolMemberRequest(Long personId, String share, String user) {
}
