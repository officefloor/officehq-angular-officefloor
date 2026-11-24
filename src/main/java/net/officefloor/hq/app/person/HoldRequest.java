package net.officefloor.hq.app.person;

/** The body of putting a person on hold: who holds them, the from-date (the sheet's today when
 *  blank) and the optional to-date (yyyy-mm-dd). */
public record HoldRequest(String user, String from, String to) {
}
