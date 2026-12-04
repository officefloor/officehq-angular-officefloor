package net.officefloor.hq.app.person;

/** The body of a retirement: the date the person is retired from (blank = the sheet's today). */
public record RetireRequest(String from) {
}
