package net.officefloor.hq.app.person;

/** A statement cancelled: whose it was and its due-total (two decimals, or n/a). */
public record CancelledStatement(String name, String dueTotal) {
}
