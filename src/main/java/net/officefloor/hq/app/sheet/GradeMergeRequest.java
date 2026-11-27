package net.officefloor.hq.app.sheet;

/** The body of merging a grade into another: the grade merged (from) and the grade it goes into. */
public record GradeMergeRequest(String from, String into) {
}
