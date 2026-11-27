package net.officefloor.hq.app.sheet;

/** A member of a pool: the person's id and name, the share percent (two decimals) and whether they are retired. */
public record PoolMemberResponse(long personId, String name, String share, boolean retired) {
}
