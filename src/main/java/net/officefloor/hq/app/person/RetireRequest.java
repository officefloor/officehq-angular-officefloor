package net.officefloor.hq.app.person;

/** Who retires a person, and the date they are retired from (yyyy-mm-dd; blank: the sheet's today). */
public record RetireRequest(String by, String from) {
}
