package net.officefloor.hq.app.sheet;

/** The body of a hold on a person: its from-date (blank = the sheet's today) and optional to-date (blank = none). */
public record HoldRequest(String from, String to) {
}
