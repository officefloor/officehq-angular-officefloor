package net.officefloor.hq.app.pool;

/** Body of an add of a pool member: the signed-in user, the person's id and the share percent (two decimals). */
public record PoolMemberRequest(String user, Long personId, String share) {
}
