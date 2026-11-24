package net.officefloor.hq.app.statement;

/** The body of taking a statement: the signed-in user, and the date it is taken as of (yyyy-mm-dd;
 *  blank or absent: now). */
public record StatementRequest(String user, String asOf) {
}
