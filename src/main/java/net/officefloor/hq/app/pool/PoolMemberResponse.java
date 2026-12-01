package net.officefloor.hq.app.pool;

/**
 * A member of a pool: a person (personId set, pool null) or another pool of the sheet (pool its name, personId
 * null), with its name, its share percent (two decimals) and whether it is retired (a person only), and the membership's from- and to-dates (yyyy-mm-dd, null when not set).
 */
public record PoolMemberResponse(Long personId, String name, String share, boolean retired, String pool, String from, String to) {
}
