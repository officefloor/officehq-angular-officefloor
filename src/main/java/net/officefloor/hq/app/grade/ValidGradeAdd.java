package net.officefloor.hq.app.grade;

/** A checked addition of a grade: who adds it, the sheet and the grade. */
public record ValidGradeAdd(String user, String sheetId, String grade) {
}
