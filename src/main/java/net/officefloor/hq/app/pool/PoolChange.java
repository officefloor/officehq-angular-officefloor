package net.officefloor.hq.app.pool;

/** A validated pool (name trimmed) to add to a sheet by a user. */
public record PoolChange(String sheetId, String user, String name) {
}
