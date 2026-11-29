package net.officefloor.hq.app.pool;

/** A checked add of a pool: who adds it, the sheet and the name (trimmed). */
public record ValidPool(String user, String sheetId, String name) {
}
