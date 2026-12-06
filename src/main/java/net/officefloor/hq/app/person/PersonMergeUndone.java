package net.officefloor.hq.app.person;

/** A merge just undone: the person restored and the person they had been merged into, both as now stored. */
public record PersonMergeUndone(Person restored, Person from) {
}
