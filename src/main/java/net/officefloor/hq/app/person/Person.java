package net.officefloor.hq.app.person;

/** A person on a sheet, as the screen shows it: its id, name, grade (A, B or C) and the version
 *  of it that is stored (raised by one on every edit). */
public record Person(long id, String name, String grade, long version) {
}
