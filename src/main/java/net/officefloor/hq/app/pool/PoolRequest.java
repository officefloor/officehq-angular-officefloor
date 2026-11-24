package net.officefloor.hq.app.pool;

/** Add a pool: its name, by the signed-in user. */
public record PoolRequest(String name, String user) {
}
