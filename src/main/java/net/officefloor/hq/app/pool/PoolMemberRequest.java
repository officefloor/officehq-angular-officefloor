package net.officefloor.hq.app.pool;

/** Request body to add a member to a pool: who is acting, the pool, the person's id and the share percent. */
public record PoolMemberRequest(String user, String pool, String personId, String share) {
}
