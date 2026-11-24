package net.officefloor.hq.app.person;

/** The body of adding an alias: the alias and who makes the change. */
public record AliasRequest(String alias, String user) {
}
