package net.officefloor.hq.app.person;

/** Body of a retirement: the date retired from (yyyy-mm-dd); blank takes the sheet's today. */
public record RetireRequest(String from) {
}
