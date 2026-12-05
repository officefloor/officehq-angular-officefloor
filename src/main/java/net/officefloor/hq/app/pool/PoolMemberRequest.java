package net.officefloor.hq.app.pool;

/** A person to add to a pool, with their share percent (two decimals). */
public record PoolMemberRequest(String pool, String personId, String share) {
}
