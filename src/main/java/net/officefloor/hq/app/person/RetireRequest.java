package net.officefloor.hq.app.person;

/** Body of a retirement: the date the person is retired from (yyyy-MM-dd; blank for the sheet's today). */
public record RetireRequest(String from) {
}
