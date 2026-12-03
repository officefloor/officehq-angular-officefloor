package net.officefloor.hq.app.person;

/** Body of a hold: its from-date (yyyy-mm-dd; blank takes the sheet's today) and optional to-date. */
public record HoldRequest(String from, String to) {
}
