package net.officefloor.hq.app.pool;

/**
 * Request body to add a member to a pool: who is acting, the pool, the person's id and the share percent; or, with
 * memberPool set (and no person), another pool of the sheet as the member.
 */
public record PoolMemberRequest(String user, String pool, String personId, String share, String memberPool, String from, String to) {
}
