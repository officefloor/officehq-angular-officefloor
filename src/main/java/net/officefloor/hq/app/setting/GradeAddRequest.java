package net.officefloor.hq.app.setting;

/** Request body to add a grade: who is acting and the grade's code. */
public record GradeAddRequest(String user, String grade) {
}
