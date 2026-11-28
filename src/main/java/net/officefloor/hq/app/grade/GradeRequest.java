package net.officefloor.hq.app.grade;

/** Who retires a grade, and the grade. */
public record GradeRequest(String by, String grade) {
}
