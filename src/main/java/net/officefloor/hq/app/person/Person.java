package net.officefloor.hq.app.person;

/** A person on a sheet, as stored. */
public record Person(long id, String sheetId, String name, String grade) {
}
