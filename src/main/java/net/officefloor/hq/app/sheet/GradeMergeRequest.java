package net.officefloor.hq.app.sheet;

/** The body of a grade merge: the grade merged and the grade it is merged into. */
public record GradeMergeRequest(String from, String into) {
}
