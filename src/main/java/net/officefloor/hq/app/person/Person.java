package net.officefloor.hq.app.person;

/** A person on a sheet as the screen sees it; version goes up by one each time they are saved. */
public record Person(long id, String name, String grade, long version) {
}
