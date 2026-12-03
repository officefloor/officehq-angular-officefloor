package net.officefloor.hq.app.pool;

/** A member of a pool: the person and their share percent (two decimals). */
public record PoolMember(long personId, String name, String share) {
}
