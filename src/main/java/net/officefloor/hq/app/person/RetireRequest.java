package net.officefloor.hq.app.person;

/** The body of retiring a person: the date they are retired from (blank for the sheet's today)
 *  and who makes the change. */
public record RetireRequest(String date, String user) {
}
