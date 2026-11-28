package net.officefloor.hq.app.person;

/** Who puts a person on hold, from a date (blank: the sheet's today) to an optional date. */
public record HoldRequest(String by, String from, String to) {
}
