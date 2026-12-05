package net.officefloor.hq.app.person;

/** A merge just made: the person merged (as they were) and the person merged into, as now stored. */
public record PersonMerged(Person from, Person into) {
}
