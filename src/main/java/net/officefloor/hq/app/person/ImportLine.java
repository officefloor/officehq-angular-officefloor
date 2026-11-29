package net.officefloor.hq.app.person;

/** A checked line of an import: its values, and the id of the person on the sheet it updates (null: it adds a person). */
public record ImportLine(PersonRequest person, Long updates) {
}
