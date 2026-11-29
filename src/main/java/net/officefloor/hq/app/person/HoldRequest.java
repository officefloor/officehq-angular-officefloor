package net.officefloor.hq.app.person;

/** Body of a hold of a person: the signed-in user, its from-date (blank for the sheet's today) and its to-date (blank for none). */
public record HoldRequest(String user, String from, String to) {
}
