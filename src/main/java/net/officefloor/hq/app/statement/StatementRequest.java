package net.officefloor.hq.app.statement;

/** The body of a statement: the date it is taken as of (blank = now, on the sheet's today). */
public record StatementRequest(String asof) {
}
