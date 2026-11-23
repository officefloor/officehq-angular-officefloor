package net.officefloor.hq.app.person;

/** Body of a hold: its from-date (yyyy-MM-dd; blank for the sheet's today) and its optional to-date
 *  (yyyy-MM-dd; blank for open-ended). */
public record HoldRequest(String from, String to) {
}
