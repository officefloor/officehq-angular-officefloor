package net.officefloor.hq.app.person;

/**
 * Who adds or edits a person, and the person's name and grade (A, B or C). An edit carries the
 * version of the person it was made from, and the date the grade applies from (yyyy-mm-dd; blank:
 * the sheet's today), and their own terms in days (blank: none). A person's first grade applies from the beginning of time, so an add ignores it.
 * Their contact (blank: none), and their tags (comma separated; null: left as they are on an edit, none on an add).
 * The date their terms apply from (yyyy-mm-dd; blank: from the beginning of time).
 */
public record PersonRequest(String by, String name, String grade, Long version, String gradeFrom, String terms,
        String contact, String tags, String termsFrom) {

    public PersonRequest(String by, String name, String grade, Long version, String gradeFrom, String terms,
            String contact, String tags) {
        this(by, name, grade, version, gradeFrom, terms, contact, tags, null);
    }

    public PersonRequest(String by, String name, String grade, Long version, String gradeFrom, String terms,
            String contact) {
        this(by, name, grade, version, gradeFrom, terms, contact, null);
    }
}
