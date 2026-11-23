package net.officefloor.hq.app.setting;

/** Request body to retire a grade: who is acting and the grade. */
public record GradeRetireRequest(String user, String grade) {
}
