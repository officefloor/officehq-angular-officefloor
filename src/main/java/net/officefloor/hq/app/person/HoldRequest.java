package net.officefloor.hq.app.person;

/** Request body to put a person on hold from a date (blank: the sheet's today) to an optional date, and who is acting. */
public record HoldRequest(String user, String from, String to) {
}
