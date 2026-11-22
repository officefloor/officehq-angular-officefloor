package net.officefloor.hq.app.person;

/** Request body to retire a person: who is acting, and the date (yyyy-mm-dd) they retire from; blank takes the sheet's today. */
public record RetireRequest(String user, String from) {
}
