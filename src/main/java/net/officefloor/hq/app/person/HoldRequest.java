package net.officefloor.hq.app.person;

/** Body of a hold or release of a person: the signed-in user. */
public record HoldRequest(String user) {
}
