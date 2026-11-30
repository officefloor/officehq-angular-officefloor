package net.officefloor.hq.app.pool;

/** A member of a pool: the person, their share percent (two decimals) and whether they are retired. */
public record PoolMemberResponse(long personId, String name, String share, boolean retired) {
}
