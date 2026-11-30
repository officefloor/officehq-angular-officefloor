package net.officefloor.hq.app.grade;

/** Body of a merge of a grade into another: the signed-in user, the grade merged and the grade it goes into. */
public record GradeMergeRequest(String user, String from, String into) {
}
