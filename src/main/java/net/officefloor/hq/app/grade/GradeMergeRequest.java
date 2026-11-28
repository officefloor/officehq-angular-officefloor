package net.officefloor.hq.app.grade;

/** Who merges a grade, the grade merged and the grade its people are given. */
public record GradeMergeRequest(String by, String from, String into) {
}
