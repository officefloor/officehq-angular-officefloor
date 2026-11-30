package net.officefloor.hq.app.grade;

/** A checked retirement of a grade: who retires it, the sheet and the grade. */
public record ValidGradeRetire(String user, String sheetId, String grade) {
}
