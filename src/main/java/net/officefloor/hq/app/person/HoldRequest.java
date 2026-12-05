package net.officefloor.hq.app.person;

/** The body of a hold: its from-date (blank = the sheet's today) and its optional to-date (blank = open-ended). */
public record HoldRequest(String from, String to) {
}
