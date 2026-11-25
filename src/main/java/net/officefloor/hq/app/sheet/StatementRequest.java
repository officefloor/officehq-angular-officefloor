package net.officefloor.hq.app.sheet;

/** Body of a statement: the date it is taken as of (yyyy-MM-dd; blank or absent: now, on the sheet's today). */
public record StatementRequest(String asOf) {
}
