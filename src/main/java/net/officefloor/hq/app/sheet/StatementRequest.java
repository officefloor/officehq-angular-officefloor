package net.officefloor.hq.app.sheet;

/** The body of a statement: the date it is taken as of (yyyy-MM-dd; blank or absent = now). */
public record StatementRequest(String asOf) {
}
