package net.officefloor.hq.app.sheet;

/**
 * The body of an add or edit of a person: a name (required), a grade (A, B or C) and, for an edit, the
 * version of the person the editor loaded (a save of an older version is refused) and the date the grade
 * applies from (yyyy-mm-dd; blank = the sheet's today).
 */
public record PersonRequest(String name, String grade, Long version, String gradeFrom) {
}
