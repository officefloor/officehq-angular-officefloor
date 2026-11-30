package net.officefloor.hq.app.grade;

/** Body of a retirement of a grade: the signed-in user and the grade. */
public record GradeRetireRequest(String user, String grade) {
}
