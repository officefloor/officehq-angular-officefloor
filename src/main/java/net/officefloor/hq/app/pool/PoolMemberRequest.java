package net.officefloor.hq.app.pool;

/**
 * Body of an add of a pool member: the signed-in user, the member (a person's id, or another pool's id
 * as memberPoolId — exactly one), the share percent (two decimals) and the optional from- and to-dates
 * (yyyy-mm-dd; blank for none).
 */
public record PoolMemberRequest(String user, Long personId, String share, Long memberPoolId, String from, String to) {
}
