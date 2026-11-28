package net.officefloor.hq.app.pool;

/**
 * Who adds a member to a pool, the member (a person on the same sheet, or another pool on it) and its
 * share percent (two decimals).
 */
public record PoolMemberRequest(String by, Long personId, Long poolId, String share) {
}
