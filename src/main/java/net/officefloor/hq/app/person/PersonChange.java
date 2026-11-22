package net.officefloor.hq.app.person;

/** A validated add or change of a person on a sheet (name trimmed, grade one of A, B, C). */
public record PersonChange(String sheetId, String user, String name, String grade) {
}
