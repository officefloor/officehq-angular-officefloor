package net.officefloor.hq.app.sheet;

/**
 * The body of an add or edit of a person: a name (required), a grade (A, B or C) and, for an edit, the
 * version of the person the editor loaded (a save of an older version is refused) and the date the grade
 * applies from (yyyy-mm-dd; blank = the sheet's today), and the person's own terms (whole days, 0 or more;
 * blank = none), and the person's contact (blank = none), and their tags (comma separated; null = not given, an
 * edit then keeps the person's tags), and the date the terms apply from (yyyy-mm-dd; blank = from the beginning of
 * time).
 */
public record PersonRequest(String name, String grade, Long version, String gradeFrom, String terms,
        String contact, String tags, String termsFrom) {
}
