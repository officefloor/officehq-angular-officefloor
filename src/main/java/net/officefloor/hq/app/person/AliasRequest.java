package net.officefloor.hq.app.person;

/** Body of an alias added to a person: the signed-in user and the alias as typed. */
public record AliasRequest(String user, String alias) {
}
