package net.officefloor.hq.app.person;

/**
 * Body of an add or edit of a person: the signed-in user and the person's values. An edit also
 * carries the version of the person its editor loaded.
 */
public record PersonRequest(String user, String name, String grade, Long version) {
}
