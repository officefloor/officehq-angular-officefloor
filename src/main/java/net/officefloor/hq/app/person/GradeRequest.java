package net.officefloor.hq.app.person;

/** Who gives a person a grade from the sheet's today, the grade (A, B or C) and the version of the person shown on its row. */
public record GradeRequest(String by, String grade, Long version) {
}
