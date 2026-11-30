package net.officefloor.hq.app.grade;

/** Body of an addition of a grade: the signed-in user and the grade's code. */
public record GradeAddRequest(String user, String grade) {
}
