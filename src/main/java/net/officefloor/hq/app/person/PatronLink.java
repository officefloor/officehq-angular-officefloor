package net.officefloor.hq.app.person;

/** One patron of a person on the sheet: the person's id and their patron's id. */
public record PatronLink(long personId, long patronId) {
}
