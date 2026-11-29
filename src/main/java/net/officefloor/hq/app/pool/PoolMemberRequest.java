package net.officefloor.hq.app.pool;

/**
 * Body of an add of a pool member: the signed-in user, the member (a person's id, or another pool's id
 * as memberPoolId — exactly one) and the share percent (two decimals).
 */
public record PoolMemberRequest(String user, Long personId, String share, Long memberPoolId) {
}
