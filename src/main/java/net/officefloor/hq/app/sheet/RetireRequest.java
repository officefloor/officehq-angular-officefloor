package net.officefloor.hq.app.sheet;

/** Body of a retirement of a person: the date they are retired from (yyyy-MM-dd; blank for the sheet's today). */
public record RetireRequest(String from) {
}
