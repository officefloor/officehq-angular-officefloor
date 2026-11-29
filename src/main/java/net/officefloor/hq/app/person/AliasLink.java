package net.officefloor.hq.app.person;

/** One alias of a person on the sheet: the person's id and the alias. */
public record AliasLink(long personId, String alias) {
}
