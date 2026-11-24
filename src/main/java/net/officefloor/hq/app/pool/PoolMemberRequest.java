package net.officefloor.hq.app.pool;

/** Add a member to a pool: the person's id, or the member pool's name, with a share percent, by the
 *  signed-in user. */
public record PoolMemberRequest(Long personId, String pool, String share, String user) {
}
