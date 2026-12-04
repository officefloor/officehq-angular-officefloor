package net.officefloor.hq.app.grade;

/** The body of a grade merge: the grade merged (from) and the grade its people are given (into). */
public record GradeMergeRequest(String from, String into) {
}
