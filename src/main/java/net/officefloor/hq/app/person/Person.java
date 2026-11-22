package net.officefloor.hq.app.person;

/** A person as stored on a sheet. */
public record Person(long id, String sheetId, String name, String grade, long version) {
}
