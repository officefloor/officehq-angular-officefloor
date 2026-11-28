package net.officefloor.hq.app.pool;

/**
 * Who adds a member to a pool, the member (a person on the same sheet, or another pool on it), its
 * share percent (two decimals) and the optional from-date and to-date (yyyy-mm-dd, inclusive) of the
 * membership.
 */
public record PoolMemberRequest(String by, Long personId, Long poolId, String share, String from, String to) {
}
