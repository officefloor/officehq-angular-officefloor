package net.officefloor.hq.app.setting;

/** A validated grade to retire on a sheet by a user. */
public record GradeRetireChange(String sheetId, String user, String grade) {
}
