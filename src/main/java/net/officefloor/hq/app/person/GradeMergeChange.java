package net.officefloor.hq.app.person;

/** A validated grade merge: the grade merged ({@code from}) and the grade its people are given ({@code into}). */
public record GradeMergeChange(String sheetId, String user, String from, String into) {
}
