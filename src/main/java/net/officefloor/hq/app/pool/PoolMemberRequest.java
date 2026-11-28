package net.officefloor.hq.app.pool;

/** Who adds a member to a pool, the person (on the same sheet) and their share percent (two decimals). */
public record PoolMemberRequest(String by, Long personId, String share) {
}
