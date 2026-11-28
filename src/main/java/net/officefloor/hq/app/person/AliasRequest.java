package net.officefloor.hq.app.person;

/** Who adds an alias to a person, and the alias. */
public record AliasRequest(String by, String alias) {
}
