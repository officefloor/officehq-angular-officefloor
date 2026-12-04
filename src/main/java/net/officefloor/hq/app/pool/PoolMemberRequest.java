package net.officefloor.hq.app.pool;

/**
 * Body of adding a member to a pool: the pool's name, the share percent and either the person's id or the member
 * pool's name (memberPool), and optional from- and to-dates (yyyy-mm-dd) of the membership.
 */
public record PoolMemberRequest(String pool, Long personId, String share, String memberPool, String from, String to) {
}
