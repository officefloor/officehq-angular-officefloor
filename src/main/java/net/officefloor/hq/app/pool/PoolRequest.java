package net.officefloor.hq.app.pool;

/** Who adds a pool, and its name. */
public record PoolRequest(String by, String name) {
}
