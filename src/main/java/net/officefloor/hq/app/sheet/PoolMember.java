package net.officefloor.hq.app.sheet;

/** A member of a pool: the person (id and name), their share percent (two decimals) and whether they are retired. */
public record PoolMember(long personId, String name, String share, boolean retired) {
}
