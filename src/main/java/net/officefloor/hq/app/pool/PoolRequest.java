package net.officefloor.hq.app.pool;

/** Request body to add a pool: who is acting and the pool's name. */
public record PoolRequest(String user, String name) {
}
