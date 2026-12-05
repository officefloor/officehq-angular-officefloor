package net.officefloor.hq.app.pool;

/**
 * A member to add to a pool: a person (personId) or another pool (memberPool, by name), with a share percent (two
 * decimals), and an optional from-date and to-date (yyyy-mm-dd) of the membership.
 */
public record PoolMemberRequest(String pool, String personId, String memberPool, String share, String from, String to) {
}
