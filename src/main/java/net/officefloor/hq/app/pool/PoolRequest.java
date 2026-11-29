package net.officefloor.hq.app.pool;

/** Body of an add of a pool: the signed-in user and the pool's name. */
public record PoolRequest(String user, String name) {
}
