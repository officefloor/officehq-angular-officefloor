package net.officefloor.hq.app.pool;

/** Add a member to a pool: the person's id, or the member pool's name, with a share percent, an
 *  optional from-date and to-date (yyyy-mm-dd; blank for open), by the signed-in user. */
public record PoolMemberRequest(Long personId, String pool, String share, String from, String to, String user) {
}
