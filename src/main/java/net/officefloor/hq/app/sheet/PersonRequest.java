package net.officefloor.hq.app.sheet;

/**
 * Body of an add or edit of a person: the name, the grade (A, B or C) and the date the grade applies from
 * ({@code gradeFrom}, yyyy-MM-dd; blank: the sheet's today; ignored on an add, whose grade applies from the beginning
 * of time). On an edit, {@code version} is the version of the person the editor loaded (null: not checked); the edit
 * is refused when it has moved on;
 * {@code terms} are the person's own terms in days (blank: none); {@code contact} the person's contact (stored trimmed
 * and lower-cased; blank: none); {@code tags} the person's tags (comma separated; stored trimmed, lower-cased,
 * without repeats, sorted and comma joined; blank: none); {@code termsFrom} the date the terms apply from (yyyy-MM-dd;
 * blank: from the beginning of time; ignored on an add).
 */
public record PersonRequest(String name, String grade, Integer version, String gradeFrom, String terms, String contact,
        String tags, String termsFrom) {
}
