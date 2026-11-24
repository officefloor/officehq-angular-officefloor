package net.officefloor.hq.app.person;

/** Body of a grade merge: the grade merged away ({@code from}) and the grade its people are given ({@code into}). */
public record GradeMergeRequest(String from, String into) {
}
