package net.officefloor.hq.app.grade;

/** A grade merge that has been read and checked: two different grades, each A, B or C. */
public record ValidGradeMerge(String from, String into) {
}
