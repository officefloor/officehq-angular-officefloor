package net.officefloor.hq.app.sheet;

/** Body of a new hold of a person: its from-date (blank for the sheet's today) and optional to-date, yyyy-MM-dd. */
public record HoldRequest(String from, String to) {
}
