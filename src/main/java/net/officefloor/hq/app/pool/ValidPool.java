package net.officefloor.hq.app.pool;

/** A pool to add that passed validation: its name trimmed and not blank. */
public record ValidPool(String user, String name) {
}
