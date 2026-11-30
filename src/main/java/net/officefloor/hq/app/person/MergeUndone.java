package net.officefloor.hq.app.person;

/** A merge that was undone: the name of the person restored and of the person they had been merged into. */
public record MergeUndone(String name, String from) {
}
