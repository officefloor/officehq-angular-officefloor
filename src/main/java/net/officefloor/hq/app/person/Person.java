package net.officefloor.hq.app.person;

/** A person on a sheet, as the screen shows it: its id, name and grade (A, B or C). */
public record Person(long id, String name, String grade) {
}
