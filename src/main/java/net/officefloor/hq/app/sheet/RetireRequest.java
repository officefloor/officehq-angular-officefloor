package net.officefloor.hq.app.sheet;

/** The body of a retirement of a person: the date they are retired from (yyyy-MM-dd; blank = the sheet's today). */
public record RetireRequest(String date) {
}
