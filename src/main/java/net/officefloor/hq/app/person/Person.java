package net.officefloor.hq.app.person;

/** A person on a sheet, as stored, with the version its last edit gave it. */
public record Person(long id, String sheetId, String name, String grade, long version) {
}
