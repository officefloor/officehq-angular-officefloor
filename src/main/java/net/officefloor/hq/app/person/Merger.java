package net.officefloor.hq.app.person;

/** A merge done: the merged person's name and the name of the person they were merged into. */
public record Merger(String from, String into) {
}
