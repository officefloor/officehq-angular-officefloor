package net.officefloor.hq.app.setting;

/** A validated grade to add to a sheet by a user. */
public record GradeAddChange(String sheetId, String user, String grade) {
}
