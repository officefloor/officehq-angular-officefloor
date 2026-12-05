package net.officefloor.hq.app.person;

/** A patron just named: the person as now stored, and the patron. */
public record PatronAdded(Person person, Person patron) {
}
