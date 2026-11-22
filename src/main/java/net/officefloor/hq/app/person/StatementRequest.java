package net.officefloor.hq.app.person;

/** Request body to take a person's statement: who is acting, and the date it is taken as of (yyyy-mm-dd; blank: now). */
public record StatementRequest(String user, String asOf) {
}
