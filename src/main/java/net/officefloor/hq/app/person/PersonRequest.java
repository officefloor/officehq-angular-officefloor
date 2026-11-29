package net.officefloor.hq.app.person;

/**
 * Body of an add or edit of a person: the signed-in user and the person's values. An edit also
 * carries the version of the person its editor loaded. gradeFrom is the date the grade is recorded
 * from (yyyy-mm-dd; blank for the sheet's today). terms is the person's own terms in whole days (blank for none). contact is the person's contact (trimmed and lower-cased once checked; blank for none).
 */
public record PersonRequest(String user, String name, String grade, Long version, String gradeFrom, String terms, String contact) {
}
