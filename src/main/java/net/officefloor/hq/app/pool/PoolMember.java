package net.officefloor.hq.app.pool;

/**
 * A member of a pool: a person (personId, their name, pool null) or another pool (personId null, name and pool its
 * name), with the share percent (two decimals) and the membership's optional from- and to-dates (yyyy-mm-dd).
 */
public record PoolMember(Long personId, String name, String share, String pool, String from, String to) {
}
