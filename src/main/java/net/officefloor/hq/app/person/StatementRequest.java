package net.officefloor.hq.app.person;

/** Who takes a person's statement, and the date it is taken as of (blank: now, on the sheet's today). */
public record StatementRequest(String by, String asof) {
}
