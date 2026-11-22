package net.officefloor.hq.app.person;

/** Request body to give a person an alias, and who is acting. */
public record AliasRequest(String user, String alias) {
}
