package net.officefloor.hq.app.settings;

/** Retire a grade, by the signed-in user. */
public record GradeRetireRequest(String grade, String user) {
}
