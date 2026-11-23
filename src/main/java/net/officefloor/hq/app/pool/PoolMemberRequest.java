package net.officefloor.hq.app.pool;

/** Body of adding a member to a pool: the pool's name, the person's id (or, for a pool as the member,
 *  memberPool: that pool's name) the share percent and the optional from- and to-dates (yyyy-mm-dd). */
public record PoolMemberRequest(String pool, Long personId, String share, String memberPool, String from, String to) {
}
