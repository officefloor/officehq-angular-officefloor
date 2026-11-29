package net.officefloor.hq.app.person;

/** Body of a retirement of a person: the signed-in user and the date as typed (blank for today). */
public record RetireRequest(String user, String from) {
}
